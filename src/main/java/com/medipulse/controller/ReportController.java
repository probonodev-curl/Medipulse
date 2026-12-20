package com.medipulse.controller;

import com.medipulse.dto.ReportDtos.PageResponse;
import com.medipulse.dto.ReportDtos.ReportResponse;
import com.medipulse.dto.ReportDtos.ReportStatusResponse;
import com.medipulse.service.ReportQueryService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class ReportController {

    private final ReportQueryService queryService;

    public ReportController(ReportQueryService queryService) {
        this.queryService = queryService;
    }

    @GetMapping("/reports/{id}")
    public ReportResponse getReport(@PathVariable Long id) {
        return queryService.getReportById(id);
    }

    @GetMapping("/reports/by-tracking/{trackingId}")
    public ReportResponse getReportByTracking(@PathVariable String trackingId) {
        return queryService.getReportByTrackingId(trackingId);
    }

    @GetMapping("/reports/{id}/status")
    public ReportStatusResponse getStatus(@PathVariable Long id) {
        return queryService.getStatus(id);
    }

    @GetMapping("/patients/{code}/reports")
    public PageResponse<ReportResponse> getPatientReports(
        @PathVariable String code,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "10") int size
    ) {
        return queryService.getPatientReports(code, page, size);
    }
}
