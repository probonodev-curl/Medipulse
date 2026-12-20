package com.medipulse.kafka;

import com.medipulse.config.KafkaTopicConfig;
import com.medipulse.dto.KafkaEvents.RawLabResultEvent;
import com.medipulse.service.ReportProcessingService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Component
@ConditionalOnProperty(name = "medipulse.pipeline.mode", havingValue = "kafka")
public class LabProcessingConsumer {

    private final ReportProcessingService processingService;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;

    public LabProcessingConsumer(ReportProcessingService processingService,
                                 KafkaTemplate<String, String> kafkaTemplate,
                                 ObjectMapper objectMapper) {
        this.processingService = processingService;
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
    }

    @KafkaListener(topics = KafkaTopicConfig.TOPIC_RAW, groupId = "medipulse-processor")
    public void onRawResult(String payload) {
        RawLabResultEvent event = objectMapper.readValue(payload, RawLabResultEvent.class);
        processingService.processRawEvent(event).ifPresent(result -> {
            kafkaTemplate.send(
                KafkaTopicConfig.TOPIC_PROCESSED,
                event.trackingId(),
                objectMapper.writeValueAsString(result.processedEvent())
            );
            result.criticalAlert().ifPresent(alert -> kafkaTemplate.send(
                KafkaTopicConfig.TOPIC_CRITICAL,
                event.trackingId(),
                objectMapper.writeValueAsString(alert)
            ));
        });
    }
}
