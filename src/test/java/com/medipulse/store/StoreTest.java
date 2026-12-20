package com.medipulse.store;

import static org.assertj.core.api.Assertions.assertThat;

import com.medipulse.dto.ReportDtos.ReportResponse;
import com.medipulse.model.ReportStatus;
import com.medipulse.model.ResultFlag;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

class StoreTest {

    @Test
    void idempotencyStoreClaimsOnceAndReturnsExistingOnDuplicate() {
        IdempotencyStore store = new IdempotencyStore(false, null);

        assertThat(store.claimOrGetExisting("key-1", "MP-AAA111", Duration.ofMinutes(5))).isEmpty();
        assertThat(store.claimOrGetExisting("key-1", "MP-BBB222", Duration.ofMinutes(5)))
            .contains("MP-AAA111");
    }

    @Test
    void cacheStoreSupportsPutGetAndEvict() {
        CacheStore store = new CacheStore(false, null, new ObjectMapper());
        ReportResponse report = new ReportResponse(
            1L, "MP-1", "PAT-01", "CBC", Instant.now(),
            ReportStatus.SUMMARIZED, ResultFlag.NORMAL, "ok", "mock", "v1", List.of()
        );

        store.putReport(1L, report, Duration.ofMinutes(5));
        assertThat(store.getReport(1L)).isPresent();

        store.evictReport(1L);
        assertThat(store.getReport(1L)).isEmpty();
    }

    @Test
    void rateLimiterEnforcesWindowCap() {
        RateLimiterStore limiter = new RateLimiterStore(false, null);

        assertThat(limiter.allowRequest("tech1", 2, Duration.ofMinutes(1))).isTrue();
        assertThat(limiter.allowRequest("tech1", 2, Duration.ofMinutes(1))).isTrue();
        assertThat(limiter.allowRequest("tech1", 2, Duration.ofMinutes(1))).isFalse();
    }
}
