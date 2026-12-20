package com.medipulse.dto;

import com.medipulse.model.ResultFlag;
import java.time.Instant;
import java.util.List;

public final class KafkaEvents {
    private KafkaEvents() {}

    public record RawLabResultEvent(
        String trackingId,
        String patientCode,
        String ageGroup,
        String sex,
        String testType,
        Instant collectedAt,
        List<RawTestItem> results
    ) {}

    public record RawTestItem(
        String parameterName,
        Double value,
        String unit
    ) {}

    public record ProcessedReportEvent(
        Long reportId,
        String trackingId,
        String testType,
        ResultFlag overallFlag,
        List<EvaluatedItem> items
    ) {}

    public record EvaluatedItem(
        String parameterName,
        Double value,
        String unit,
        ResultFlag flag
    ) {}

    public record CriticalAlertEvent(
        Long reportId,
        String trackingId,
        String patientCode,
        String testType,
        List<String> criticalParameters,
        Instant detectedAt
    ) {}
}
