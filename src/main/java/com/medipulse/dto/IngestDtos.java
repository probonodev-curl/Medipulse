package com.medipulse.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;

public final class IngestDtos {
    private IngestDtos() {}

    public record TestItemRequest(
        @NotBlank @Size(max = 64) String parameterName,
        @NotNull Double value,
        @NotBlank @Size(max = 32) String unit
    ) {}

    public record IngestResultRequest(
        @NotBlank @Size(max = 64) String patientCode,
        @Size(max = 32) String ageGroup,
        @Size(max = 16) String sex,
        @NotBlank @Size(max = 64) String testType,
        Instant collectedAt,
        @NotEmpty @Valid List<TestItemRequest> results
    ) {}

    public record IngestAcceptedResponse(
        String trackingId,
        String status,
        boolean duplicate
    ) {}
}
