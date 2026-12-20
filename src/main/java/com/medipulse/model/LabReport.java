package com.medipulse.model;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(
    name = "lab_reports",
    indexes = {
        @Index(name = "idx_reports_tracking_id", columnList = "tracking_id"),
        @Index(name = "idx_reports_patient_created", columnList = "patient_id, created_at"),
        @Index(name = "idx_reports_status", columnList = "status")
    }
)
public class LabReport {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tracking_id", nullable = false, unique = true, length = 64)
    private String trackingId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "patient_id", nullable = false)
    private Patient patient;

    @Column(name = "test_type", nullable = false, length = 64)
    private String testType;

    @Column(name = "collected_at", nullable = false)
    private Instant collectedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    private ReportStatus status;

    @Enumerated(EnumType.STRING)
    @Column(name = "overall_flag", nullable = false, length = 32)
    private ResultFlag overallFlag;

    @Column(name = "ai_summary", length = 2000)
    private String aiSummary;

    @Column(name = "ai_model", length = 128)
    private String aiModel;

    @Column(name = "prompt_version", length = 32)
    private String promptVersion;

    @Version
    @Column(name = "version", nullable = false)
    private Long version = 0L;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @OneToMany(mappedBy = "report", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    private List<TestResult> results = new ArrayList<>();

    protected LabReport() {
    }

    public LabReport(String trackingId, Patient patient, String testType, Instant collectedAt,
                     ReportStatus status, ResultFlag overallFlag) {
        Instant now = Instant.now();
        this.trackingId = trackingId;
        this.patient = patient;
        this.testType = testType;
        this.collectedAt = collectedAt;
        this.status = status;
        this.overallFlag = overallFlag;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public void addResult(TestResult result) {
        result.setReport(this);
        this.results.add(result);
    }

    public void markSummarized(String summary, String model, String promptVersion) {
        this.aiSummary = summary;
        this.aiModel = model;
        this.promptVersion = promptVersion;
        this.status = ReportStatus.SUMMARIZED;
        this.updatedAt = Instant.now();
    }

    public void markSummaryPending(String fallbackNote) {
        this.aiSummary = fallbackNote;
        this.status = ReportStatus.SUMMARY_PENDING;
        this.updatedAt = Instant.now();
    }

    public void setStatus(ReportStatus status) {
        this.status = status;
        this.updatedAt = Instant.now();
    }

    public Long getId() { return id; }
    public String getTrackingId() { return trackingId; }
    public Patient getPatient() { return patient; }
    public String getTestType() { return testType; }
    public Instant getCollectedAt() { return collectedAt; }
    public ReportStatus getStatus() { return status; }
    public ResultFlag getOverallFlag() { return overallFlag; }
    public String getAiSummary() { return aiSummary; }
    public String getAiModel() { return aiModel; }
    public String getPromptVersion() { return promptVersion; }
    public Long getVersion() { return version; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public List<TestResult> getResults() { return results; }
}
