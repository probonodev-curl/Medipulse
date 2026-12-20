package com.medipulse.model;

import jakarta.persistence.*;

@Entity
@Table(name = "test_results", indexes = @Index(name = "idx_test_results_report", columnList = "report_id"))
public class TestResult {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "report_id", nullable = false)
    private LabReport report;

    @Column(name = "parameter_name", nullable = false, length = 64)
    private String parameterName;

    @Column(name = "numeric_value", nullable = false)
    private Double numericValue;

    @Column(name = "unit", nullable = false, length = 32)
    private String unit;

    @Column(name = "reference_low")
    private Double referenceLow;

    @Column(name = "reference_high")
    private Double referenceHigh;

    @Enumerated(EnumType.STRING)
    @Column(name = "flag", nullable = false, length = 32)
    private ResultFlag flag;

    protected TestResult() {
    }

    public TestResult(String parameterName, Double numericValue, String unit,
                      Double referenceLow, Double referenceHigh, ResultFlag flag) {
        this.parameterName = parameterName;
        this.numericValue = numericValue;
        this.unit = unit;
        this.referenceLow = referenceLow;
        this.referenceHigh = referenceHigh;
        this.flag = flag;
    }

    void setReport(LabReport report) {
        this.report = report;
    }

    public Long getId() { return id; }
    public LabReport getReport() { return report; }
    public String getParameterName() { return parameterName; }
    public Double getNumericValue() { return numericValue; }
    public String getUnit() { return unit; }
    public Double getReferenceLow() { return referenceLow; }
    public Double getReferenceHigh() { return referenceHigh; }
    public ResultFlag getFlag() { return flag; }
}
