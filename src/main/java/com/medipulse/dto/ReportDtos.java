package com.medipulse.dto;

import com.medipulse.model.ReportStatus;
import com.medipulse.model.ResultFlag;
import java.time.Instant;
import java.util.List;

public final class ReportDtos {
    private ReportDtos() {}

    public record TestResultDto(
        String parameterName,
        Double value,
        String unit,
        Double referenceLow,
        Double referenceHigh,
        ResultFlag flag
    ) {}

    public record ReportResponse(
        Long id,
        String trackingId,
        String patientCode,
        String testType,
        Instant collectedAt,
        ReportStatus status,
        ResultFlag overallFlag,
        String aiSummary,
        String aiModel,
        String promptVersion,
        List<TestResultDto> results
    ) {}

    public record ReportStatusResponse(
        Long id,
        String trackingId,
        ReportStatus status,
        ResultFlag overallFlag,
        Instant updatedAt
    ) {}

    public record PageResponse<T>(
        List<T> items,
        int page,
        int size,
        long totalElements,
        int totalPages
    ) {}
}
