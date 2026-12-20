package com.medipulse.kafka;

import com.medipulse.config.KafkaTopicConfig;
import com.medipulse.dto.KafkaEvents.ProcessedReportEvent;
import com.medipulse.service.AiSummaryProcessor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Component
@ConditionalOnProperty(name = "medipulse.pipeline.mode", havingValue = "kafka")
public class AiSummaryConsumer {

    private final AiSummaryProcessor aiSummaryProcessor;
    private final ObjectMapper objectMapper;

    public AiSummaryConsumer(AiSummaryProcessor aiSummaryProcessor, ObjectMapper objectMapper) {
        this.aiSummaryProcessor = aiSummaryProcessor;
        this.objectMapper = objectMapper;
    }

    @KafkaListener(topics = KafkaTopicConfig.TOPIC_PROCESSED, groupId = "medipulse-ai-summarizer")
    public void onProcessedReport(String payload) {
        ProcessedReportEvent event = objectMapper.readValue(payload, ProcessedReportEvent.class);
        aiSummaryProcessor.summarizeReport(event);
    }
}
