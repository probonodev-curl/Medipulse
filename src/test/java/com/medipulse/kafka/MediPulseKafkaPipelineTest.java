package com.medipulse.kafka;

import static org.assertj.core.api.Assertions.assertThat;

import com.medipulse.config.KafkaTopicConfig;
import com.medipulse.dto.KafkaEvents.RawLabResultEvent;
import com.medipulse.dto.KafkaEvents.RawTestItem;
import com.medipulse.model.ReportStatus;
import com.medipulse.model.ResultFlag;
import com.medipulse.repository.AuditLogRepository;
import com.medipulse.repository.LabReportRepository;
import com.medipulse.service.PipelineDispatcher;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecords;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.test.EmbeddedKafkaBroker;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.kafka.test.utils.KafkaTestUtils;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

@SpringBootTest
@ActiveProfiles("test")
@DirtiesContext
@EmbeddedKafka(
    partitions = 1,
    topics = {
        KafkaTopicConfig.TOPIC_RAW,
        KafkaTopicConfig.TOPIC_PROCESSED,
        KafkaTopicConfig.TOPIC_CRITICAL,
        KafkaTopicConfig.TOPIC_DLT
    }
)
@TestPropertySource(properties = {
    "medipulse.pipeline.mode=kafka",
    "spring.kafka.bootstrap-servers=${spring.embedded.kafka.brokers}",
    "spring.kafka.admin.auto-create=true"
})
class MediPulseKafkaPipelineTest {

    @Autowired
    private PipelineDispatcher dispatcher;

    @Autowired
    private KafkaTemplate<String, String> kafkaTemplate;

    @Autowired
    private LabReportRepository reportRepository;

    @Autowired
    private AuditLogRepository auditLogRepository;

    @Autowired
    private EmbeddedKafkaBroker embeddedKafka;

    @Test
    void processesCriticalDenguePanelAcrossKafkaTopics() {
        RawLabResultEvent event = new RawLabResultEvent(
            "MP-KAFKA-CRIT1",
            "SYN-PAT-777",
            "20-30",
            "M",
            "DENGUE_PANEL",
            Instant.now(),
            List.of(
                new RawTestItem("PLATELETS", 34.0, "10^3/uL"),
                new RawTestItem("NS1_ANTIGEN", 1.8, "index")
            )
        );

        dispatcher.dispatch(event);

        Awaitility.await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> {
            var reportOpt = reportRepository.findByTrackingId("MP-KAFKA-CRIT1");
            assertThat(reportOpt).isPresent();
            var report = reportOpt.get();
            assertThat(report.getOverallFlag()).isEqualTo(ResultFlag.CRITICAL);
            assertThat(report.getStatus()).isEqualTo(ReportStatus.SUMMARIZED);
            assertThat(report.getAiSummary()).contains("not a medical diagnosis");

            boolean alertAudited = auditLogRepository.findAll().stream()
                .anyMatch(a -> "CRITICAL_ALERT_SENT".equals(a.getAction())
                    && a.getEntityId().equals(String.valueOf(report.getId())));
            assertThat(alertAudited).isTrue();
        });
    }

    @Test
    void routesMalformedEventToDeadLetterTopicAfterRetries() {
        Map<String, Object> consumerProps = KafkaTestUtils.consumerProps(embeddedKafka, "dlt-verifier", true);
        consumerProps.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        try (Consumer<String, String> dltConsumer = new DefaultKafkaConsumerFactory<>(
            consumerProps, new StringDeserializer(), new StringDeserializer()).createConsumer()) {
            embeddedKafka.consumeFromAnEmbeddedTopic(dltConsumer, KafkaTopicConfig.TOPIC_DLT);

            kafkaTemplate.send(KafkaTopicConfig.TOPIC_RAW, "bad-key", "{not-valid-json");

            ConsumerRecords<String, String> records = KafkaTestUtils.getRecords(dltConsumer, Duration.ofSeconds(10));
            assertThat(records.count()).isGreaterThanOrEqualTo(1);
            assertThat(records.iterator().next().value()).isEqualTo("{not-valid-json");
        }
    }
}
