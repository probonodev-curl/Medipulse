package com.medipulse.service;

import com.medipulse.dto.KafkaEvents.CriticalAlertEvent;
import com.medipulse.dto.KafkaEvents.EvaluatedItem;
import com.medipulse.dto.KafkaEvents.ProcessedReportEvent;
import com.medipulse.dto.KafkaEvents.RawLabResultEvent;
import com.medipulse.dto.KafkaEvents.RawTestItem;
import com.medipulse.model.AuditLog;
import com.medipulse.model.LabReport;
import com.medipulse.model.Patient;
import com.medipulse.model.ReportStatus;
import com.medipulse.model.ResultFlag;
import com.medipulse.model.TestResult;
import com.medipulse.repository.AuditLogRepository;
import com.medipulse.repository.LabReportRepository;
import com.medipulse.repository.PatientRepository;
import com.medipulse.rules.RuleEngineService;
import com.medipulse.rules.RuleEngineService.EvaluationOutcome;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReportProcessingService {

    private final PatientRepository patientRepository;
    private final LabReportRepository reportRepository;
    private final AuditLogRepository auditLogRepository;
    private final RuleEngineService ruleEngineService;

    public ReportProcessingService(PatientRepository patientRepository,
                                   LabReportRepository reportRepository,
                                   AuditLogRepository auditLogRepository,
                                   RuleEngineService ruleEngineService) {
        this.patientRepository = patientRepository;
        this.reportRepository = reportRepository;
        this.auditLogRepository = auditLogRepository;
        this.ruleEngineService = ruleEngineService;
    }

    @Transactional
    public Optional<ProcessingResult> processRawEvent(RawLabResultEvent event) {
        // DB-level duplicate guard in addition to Redis idempotency
        if (reportRepository.findByTrackingId(event.trackingId()).isPresent()) {
            return Optional.empty();
        }

        Patient patient = patientRepository.findByAnonymizedCode(event.patientCode())
            .orElseGet(() -> patientRepository.save(new Patient(
                event.patientCode(),
                event.ageGroup() != null ? event.ageGroup() : "UNKNOWN",
                event.sex() != null ? event.sex() : "U"
            )));

        ResultFlag overallFlag = ResultFlag.NORMAL;
        List<EvaluatedItem> evaluatedItems = new ArrayList<>();
        List<String> criticalParams = new ArrayList<>();

        LabReport report = new LabReport(
            event.trackingId(),
            patient,
            event.testType(),
            event.collectedAt() != null ? event.collectedAt() : Instant.now(),
            ReportStatus.PROCESSED,
            ResultFlag.NORMAL
        );

        for (RawTestItem item : event.results()) {
            EvaluationOutcome outcome = ruleEngineService.evaluate(event.testType(), item.parameterName(), item.value());
            overallFlag = ResultFlag.maxSeverity(overallFlag, outcome.flag());
            if (outcome.flag() == ResultFlag.CRITICAL) {
                criticalParams.add(item.parameterName());
            }
            report.addResult(new TestResult(
                item.parameterName(),
                item.value(),
                item.unit(),
                outcome.referenceLow(),
                outcome.referenceHigh(),
                outcome.flag()
            ));
            evaluatedItems.add(new EvaluatedItem(item.parameterName(), item.value(), item.unit(), outcome.flag()));
        }

        LabReport finalReport = new LabReport(
            report.getTrackingId(),
            patient,
            report.getTestType(),
            report.getCollectedAt(),
            ReportStatus.PROCESSED,
            overallFlag
        );
        for (TestResult tr : report.getResults()) {
            finalReport.addResult(new TestResult(
                tr.getParameterName(),
                tr.getNumericValue(),
                tr.getUnit(),
                tr.getReferenceLow(),
                tr.getReferenceHigh(),
                tr.getFlag()
            ));
        }

        LabReport saved = reportRepository.save(finalReport);
        auditLogRepository.save(new AuditLog(
            "LabReport",
            String.valueOf(saved.getId()),
            "PROCESSED",
            "trackingId=" + saved.getTrackingId() + ", overallFlag=" + overallFlag
        ));

        ProcessedReportEvent processedEvent = new ProcessedReportEvent(
            saved.getId(), saved.getTrackingId(), saved.getTestType(), overallFlag, evaluatedItems
        );
        Optional<CriticalAlertEvent> alertEvent = criticalParams.isEmpty()
            ? Optional.empty()
            : Optional.of(new CriticalAlertEvent(
                saved.getId(), saved.getTrackingId(), patient.getAnonymizedCode(),
                saved.getTestType(), criticalParams, Instant.now()
            ));
        return Optional.of(new ProcessingResult(processedEvent, alertEvent));
    }

    public record ProcessingResult(ProcessedReportEvent processedEvent, Optional<CriticalAlertEvent> criticalAlert) {}
}
