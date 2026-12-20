package com.medipulse.ai;

import static org.assertj.core.api.Assertions.assertThat;

import com.medipulse.ai.AiSummaryService.SummaryOutcome;
import com.medipulse.dto.KafkaEvents.EvaluatedItem;
import com.medipulse.model.ResultFlag;
import com.sun.net.httpserver.HttpServer;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

class AiSummaryServiceTest {

    @Test
    void callsLlmGatewayAndAppendsDisclaimer() throws Exception {
        AtomicReference<String> receivedApiKey = new AtomicReference<>();
        AtomicReference<String> receivedBody = new AtomicReference<>();

        HttpServer server = HttpServer.create(new InetSocketAddress(0), 0);
        server.createContext("/v1/chat", exchange -> {
            receivedApiKey.set(exchange.getRequestHeaders().getFirst("X-API-Key"));
            receivedBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] resp = "{\"text\":\"Platelets are low; follow up promptly.\",\"cache_hit\":false}".getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, resp.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(resp);
            }
        });
        server.start();
        try {
            String url = "http://127.0.0.1:" + server.getAddress().getPort();
            AiSummaryService service = new AiSummaryService("gateway", url, "gw_test_123", "", "llama3.2:3b", 2000);

            SummaryOutcome outcome = service.generateSummary(
                "DENGUE_PANEL",
                ResultFlag.CRITICAL,
                List.of(new EvaluatedItem("PLATELETS", 38.0, "10^3/uL", ResultFlag.CRITICAL))
            );

            assertThat(outcome.available()).isTrue();
            assertThat(outcome.text()).contains("Platelets are low").contains("not a medical diagnosis");
            assertThat(receivedApiKey.get()).isEqualTo("gw_test_123");
            assertThat(receivedBody.get()).contains("PLATELETS").doesNotContain("patientCode");
        } finally {
            server.stop(0);
        }
    }

    @Test
    void opensCircuitBreakerAndFallsBackWhenGatewayIsDown() {
        AiSummaryService service = new AiSummaryService(
            "gateway", "http://127.0.0.1:19999", "gw_test", "", "llama3.2:3b", 300
        );
        List<EvaluatedItem> items = List.of(new EvaluatedItem("HEMOGLOBIN", 9.0, "g/dL", ResultFlag.LOW));

        SummaryOutcome first = service.generateSummary("CBC", ResultFlag.LOW, items);
        SummaryOutcome second = service.generateSummary("CBC", ResultFlag.LOW, items);

        assertThat(first.available()).isFalse();
        assertThat(second.available()).isFalse();
        assertThat(service.getCircuitState()).isEqualTo(CircuitBreaker.State.OPEN);
    }
}
