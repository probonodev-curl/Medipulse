package com.medipulse.service;

import com.medipulse.dto.ReportDtos.PageResponse;
import com.medipulse.dto.ReportDtos.ReportResponse;
import com.medipulse.dto.ReportDtos.ReportStatusResponse;
import com.medipulse.dto.ReportDtos.TestResultDto;
import com.medipulse.model.LabReport;
import com.medipulse.repository.LabReportRepository;
import com.medipulse.store.CacheStore;
import java.time.Duration;
import java.util.List;
import java.util.NoSuchElementException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class ReportQueryService {

    private static final Duration CACHE_TTL = Duration.ofMinutes(10);

    private final LabReportRepository reportRepository;
    private final CacheStore cacheStore;

    public ReportQueryService(LabReportRepository reportRepository, CacheStore cacheStore) {
        this.reportRepository = reportRepository;
        this.cacheStore = cacheStore;
    }

    public ReportResponse getReportById(Long id) {
        return cacheStore.getReport(id).orElseGet(() -> {
            LabReport report = reportRepository.findWithDetailsById(id)
                .orElseThrow(() -> new NoSuchElementException("Report not found: " + id));
            ReportResponse response = toDto(report);
            cacheStore.putReport(id, response, CACHE_TTL);
            return response;
        });
    }

    public ReportResponse getReportByTrackingId(String trackingId) {
        LabReport report = reportRepository.findWithDetailsByTrackingId(trackingId)
            .orElseThrow(() -> new NoSuchElementException("Report not found for trackingId: " + trackingId));
        return toDto(report);
    }

    public ReportStatusResponse getStatus(Long id) {
        LabReport report = reportRepository.findById(id)
            .orElseThrow(() -> new NoSuchElementException("Report not found: " + id));
        return new ReportStatusResponse(
            report.getId(),
            report.getTrackingId(),
            report.getStatus(),
            report.getOverallFlag(),
            report.getUpdatedAt()
        );
    }

    public PageResponse<ReportResponse> getPatientReports(String patientCode, int page, int size) {
        int clampedSize = Math.min(Math.max(size, 1), 50);
        Page<LabReport> reports = reportRepository.findByPatientCodeWithDetails(
            patientCode, PageRequest.of(Math.max(page, 0), clampedSize)
        );
        List<ReportResponse> items = reports.getContent().stream().map(this::toDto).toList();
        return new PageResponse<>(
            items,
            reports.getNumber(),
            reports.getSize(),
            reports.getTotalElements(),
            reports.getTotalPages()
        );
    }

    private ReportResponse toDto(LabReport report) {
        List<TestResultDto> results = report.getResults().stream()
            .map(r -> new TestResultDto(
                r.getParameterName(),
                r.getNumericValue(),
                r.getUnit(),
                r.getReferenceLow(),
                r.getReferenceHigh(),
                r.getFlag()
            ))
            .toList();
        return new ReportResponse(
            report.getId(),
            report.getTrackingId(),
            report.getPatient().getAnonymizedCode(),
            report.getTestType(),
            report.getCollectedAt(),
            report.getStatus(),
            report.getOverallFlag(),
            report.getAiSummary(),
            report.getAiModel(),
            report.getPromptVersion(),
            results
        );
    }
}
