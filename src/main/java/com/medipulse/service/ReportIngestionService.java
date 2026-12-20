package com.medipulse.service;

import com.medipulse.dto.IngestDtos.IngestAcceptedResponse;
import com.medipulse.dto.IngestDtos.IngestResultRequest;
import com.medipulse.dto.KafkaEvents.RawLabResultEvent;
import com.medipulse.dto.KafkaEvents.RawTestItem;
import com.medipulse.store.IdempotencyStore;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class ReportIngestionService {

    private static final Duration IDEMPOTENCY_TTL = Duration.ofHours(24);

    private final IdempotencyStore idempotencyStore;
    private final PipelineDispatcher pipelineDispatcher;

    public ReportIngestionService(IdempotencyStore idempotencyStore,
                                  PipelineDispatcher pipelineDispatcher) {
        this.idempotencyStore = idempotencyStore;
        this.pipelineDispatcher = pipelineDispatcher;
    }

    public IngestAcceptedResponse ingest(IngestResultRequest request, String idempotencyKey) {
        String candidateTrackingId = "MP-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            Optional<String> existing = idempotencyStore.claimOrGetExisting(
                idempotencyKey.trim(), candidateTrackingId, IDEMPOTENCY_TTL
            );
            if (existing.isPresent()) {
                return new IngestAcceptedResponse(existing.get(), "DUPLICATE_IGNORED", true);
            }
        }

        List<RawTestItem> items = request.results().stream()
            .map(r -> new RawTestItem(r.parameterName().trim(), r.value(), r.unit().trim()))
            .toList();

        RawLabResultEvent event = new RawLabResultEvent(
            candidateTrackingId,
            request.patientCode().trim(),
            request.ageGroup(),
            request.sex(),
            request.testType().trim().toUpperCase(),
            request.collectedAt() != null ? request.collectedAt() : Instant.now(),
            items
        );
        pipelineDispatcher.dispatch(event);
        return new IngestAcceptedResponse(candidateTrackingId, "ACCEPTED", false);
    }
}
