package com.medipulse.service;

import com.medipulse.dto.KafkaEvents.RawLabResultEvent;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

/**
 * Local in-memory async pipeline dispatcher used when Kafka is not running
 * (medipulse.pipeline.mode=in-memory).
 */
@Component
@ConditionalOnProperty(name = "medipulse.pipeline.mode", havingValue = "in-memory", matchIfMissing = true)
public class InMemoryAsyncPipelineDispatcher implements PipelineDispatcher {

    private final ReportProcessingService processingService;
    private final AiSummaryProcessor aiSummaryProcessor;
    private final CriticalAlertHandler criticalAlertHandler;

    public InMemoryAsyncPipelineDispatcher(ReportProcessingService processingService,
                                           AiSummaryProcessor aiSummaryProcessor,
                                           CriticalAlertHandler criticalAlertHandler) {
        this.processingService = processingService;
        this.aiSummaryProcessor = aiSummaryProcessor;
        this.criticalAlertHandler = criticalAlertHandler;
    }

    @Override
    @Async
    public void dispatch(RawLabResultEvent event) {
        processingService.processRawEvent(event).ifPresent(result -> {
            result.criticalAlert().ifPresent(criticalAlertHandler::handleCriticalAlert);
            aiSummaryProcessor.summarizeReport(result.processedEvent());
        });
    }
}
