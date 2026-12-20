package com.medipulse.service;

import com.medipulse.dto.KafkaEvents.CriticalAlertEvent;
import com.medipulse.model.AuditLog;
import com.medipulse.repository.AuditLogRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CriticalAlertHandler {

    private static final Logger log = LoggerFactory.getLogger(CriticalAlertHandler.class);
    private final AuditLogRepository auditLogRepository;

    public CriticalAlertHandler(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    @Transactional
    public void handleCriticalAlert(CriticalAlertEvent event) {
        log.warn("CRITICAL LAB ALERT | reportId={} | trackingId={} | patient={} | testType={} | params={}",
            event.reportId(), event.trackingId(), event.patientCode(), event.testType(), event.criticalParameters());
        auditLogRepository.save(new AuditLog(
            "LabReport",
            String.valueOf(event.reportId()),
            "CRITICAL_ALERT_SENT",
            "params=" + String.join(",", event.criticalParameters())
        ));
    }
}
