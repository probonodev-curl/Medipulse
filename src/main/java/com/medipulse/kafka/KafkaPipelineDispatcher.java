package com.medipulse.kafka;

import com.medipulse.config.KafkaTopicConfig;
import com.medipulse.dto.KafkaEvents.RawLabResultEvent;
import com.medipulse.service.PipelineDispatcher;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Component
@ConditionalOnProperty(name = "medipulse.pipeline.mode", havingValue = "kafka")
public class KafkaPipelineDispatcher implements PipelineDispatcher {

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;

    public KafkaPipelineDispatcher(KafkaTemplate<String, String> kafkaTemplate, ObjectMapper objectMapper) {
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
    }

    @Override
    public void dispatch(RawLabResultEvent event) {
        String payload = objectMapper.writeValueAsString(event);
        kafkaTemplate.send(KafkaTopicConfig.TOPIC_RAW, event.patientCode(), payload);
    }
}
