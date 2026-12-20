package com.medipulse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.medipulse.model.ReportStatus;
import com.medipulse.repository.LabReportRepository;
import java.time.Duration;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class MediPulseApiAndInMemoryPipelineTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private LabReportRepository reportRepository;

    @Test
    void fullInMemoryMvpFlowWithJwtRbacIdempotencyAndQuery() throws Exception {
        String techToken = login("tech1", "tech123");
        String patientToken = login("patient1", "pat123");

        String ingestBody = """
            {
              "patientCode": "SYN-PAT-100",
              "ageGroup": "25-35",
              "sex": "F",
              "testType": "CBC",
              "results": [
                {"parameterName": "HEMOGLOBIN", "value": 10.5, "unit": "g/dL"},
                {"parameterName": "PLATELETS", "value": 220.0, "unit": "10^3/uL"}
              ]
            }
            """;

        // PATIENT role cannot ingest lab results
        mockMvc.perform(post("/api/v1/results")
                .header("Authorization", "Bearer " + patientToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(ingestBody))
            .andExpect(status().isForbidden());

        // TECH role ingests with Idempotency-Key -> 202 Accepted
        MvcResult accepted = mockMvc.perform(post("/api/v1/results")
                .header("Authorization", "Bearer " + techToken)
                .header("Idempotency-Key", "req-cbc-100")
                .contentType(MediaType.APPLICATION_JSON)
                .content(ingestBody))
            .andExpect(status().isAccepted())
            .andExpect(jsonPath("$.duplicate").value(false))
            .andReturn();

        String trackingId = objectMapper.readTree(accepted.getResponse().getContentAsString())
            .get("trackingId").asString();

        // Duplicate request with same Idempotency-Key returns same trackingId
        mockMvc.perform(post("/api/v1/results")
                .header("Authorization", "Bearer " + techToken)
                .header("Idempotency-Key", "req-cbc-100")
                .contentType(MediaType.APPLICATION_JSON)
                .content(ingestBody))
            .andExpect(status().isAccepted())
            .andExpect(jsonPath("$.trackingId").value(trackingId))
            .andExpect(jsonPath("$.duplicate").value(true));

        // Wait for async processing + AI summary
        Awaitility.await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> {
            var reportOpt = reportRepository.findByTrackingId(trackingId);
            assertThat(reportOpt).isPresent();
            assertThat(reportOpt.get().getStatus()).isEqualTo(ReportStatus.SUMMARIZED);
        });

        Long reportId = reportRepository.findByTrackingId(trackingId).orElseThrow().getId();

        // PATIENT role can read report and history
        mockMvc.perform(get("/api/v1/reports/" + reportId)
                .header("Authorization", "Bearer " + patientToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.overallFlag").value("LOW"))
            .andExpect(jsonPath("$.aiSummary").isNotEmpty());

        mockMvc.perform(get("/api/v1/patients/SYN-PAT-100/reports?page=0&size=10")
                .header("Authorization", "Bearer " + patientToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalElements").value(1));

        mockMvc.perform(get("/actuator/health"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("UP"));
    }

    private String login(String username, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}"))
            .andExpect(status().isOk())
            .andReturn();
        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        return json.get("token").asString();
    }
}
