package com.medipulse.controller;

import com.medipulse.dto.IngestDtos.IngestAcceptedResponse;
import com.medipulse.dto.IngestDtos.IngestResultRequest;
import com.medipulse.service.ReportIngestionService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/results")
public class ResultIngestionController {

    private final ReportIngestionService ingestionService;

    public ResultIngestionController(ReportIngestionService ingestionService) {
        this.ingestionService = ingestionService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    public IngestAcceptedResponse ingest(
        @Valid @RequestBody IngestResultRequest request,
        @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey
    ) {
        return ingestionService.ingest(request, idempotencyKey);
    }
}
