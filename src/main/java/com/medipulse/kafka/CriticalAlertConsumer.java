package com.medipulse.kafka;

import com.medipulse.config.KafkaTopicConfig;
import com.medipulse.dto.KafkaEvents.CriticalAlertEvent;
import com.medipulse.service.CriticalAlertHandler;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Component
@ConditionalOnProperty(name = "medipulse.pipeline.mode", havingValue = "kafka")
public class CriticalAlertConsumer {

    private final CriticalAlertHandler alertHandler;
    private final ObjectMapper objectMapper;

    public CriticalAlertConsumer(CriticalAlertHandler alertHandler, ObjectMapper objectMapper) {
        this.alertHandler = alertHandler;
        this.objectMapper = objectMapper;
    }

    @KafkaListener(topics = KafkaTopicConfig.TOPIC_CRITICAL, groupId = "medipulse-alerts")
    public void onCriticalAlert(String payload) {
        CriticalAlertEvent event = objectMapper.readValue(payload, CriticalAlertEvent.class);
        alertHandler.handleCriticalAlert(event);
    }
}
