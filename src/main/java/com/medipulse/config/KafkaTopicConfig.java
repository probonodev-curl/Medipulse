package com.medipulse.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.common.TopicPartition;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.CommonErrorHandler;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;

@Configuration
@ConditionalOnProperty(name = "medipulse.pipeline.mode", havingValue = "kafka")
public class KafkaTopicConfig {

    public static final String TOPIC_RAW = "lab.results.raw";
    public static final String TOPIC_PROCESSED = "lab.results.processed";
    public static final String TOPIC_CRITICAL = "lab.alerts.critical";
    public static final String TOPIC_DLT = "lab.results.dlt";

    @Bean
    public NewTopic rawTopic() {
        return TopicBuilder.name(TOPIC_RAW).partitions(1).replicas(1).build();
    }

    @Bean
    public NewTopic processedTopic() {
        return TopicBuilder.name(TOPIC_PROCESSED).partitions(1).replicas(1).build();
    }

    @Bean
    public NewTopic criticalTopic() {
        return TopicBuilder.name(TOPIC_CRITICAL).partitions(1).replicas(1).build();
    }

    @Bean
    public NewTopic dltTopic() {
        return TopicBuilder.name(TOPIC_DLT).partitions(1).replicas(1).build();
    }

    @Bean
    public CommonErrorHandler kafkaErrorHandler(KafkaTemplate<String, String> kafkaTemplate) {
        DeadLetterPublishingRecoverer recoverer = new DeadLetterPublishingRecoverer(
            kafkaTemplate,
            (record, ex) -> new TopicPartition(TOPIC_DLT, 0)
        );
        // Retry 2 times with 200ms delay before publishing to dead-letter topic
        return new DefaultErrorHandler(recoverer, new FixedBackOff(200L, 2L));
    }
}
