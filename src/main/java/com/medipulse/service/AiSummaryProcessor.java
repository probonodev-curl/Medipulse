package com.medipulse.service;

import com.medipulse.ai.AiSummaryService;
import com.medipulse.ai.AiSummaryService.SummaryOutcome;
import com.medipulse.dto.KafkaEvents.ProcessedReportEvent;
import com.medipulse.model.AuditLog;
import com.medipulse.model.LabReport;
import com.medipulse.repository.AuditLogRepository;
import com.medipulse.repository.LabReportRepository;
import com.medipulse.store.CacheStore;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AiSummaryProcessor {

    private final AiSummaryService aiSummaryService;
    private final LabReportRepository reportRepository;
    private final AuditLogRepository auditLogRepository;
    private final CacheStore cacheStore;

    public AiSummaryProcessor(AiSummaryService aiSummaryService,
                              LabReportRepository reportRepository,
                              AuditLogRepository auditLogRepository,
                              CacheStore cacheStore) {
        this.aiSummaryService = aiSummaryService;
        this.reportRepository = reportRepository;
        this.auditLogRepository = auditLogRepository;
        this.cacheStore = cacheStore;
    }

    @Transactional
    public void summarizeReport(ProcessedReportEvent event) {
        LabReport report = reportRepository.findById(event.reportId()).orElse(null);
        if (report == null) {
            return;
        }

        SummaryOutcome outcome = aiSummaryService.generateSummary(
            event.testType(), event.overallFlag(), event.items()
        );
        if (outcome.available()) {
            report.markSummarized(outcome.text(), outcome.modelUsed(), AiSummaryService.PROMPT_VERSION);
        } else {
            report.markSummaryPending(outcome.text());
        }
        reportRepository.save(report);
        cacheStore.evictReport(report.getId());

        auditLogRepository.save(new AuditLog(
            "LabReport",
            String.valueOf(report.getId()),
            outcome.available() ? "SUMMARIZED" : "SUMMARY_PENDING",
            "model=" + outcome.modelUsed()
        ));
    }
}
