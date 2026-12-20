package com.medipulse.model;

import jakarta.persistence.*;

@Entity
@Table(
    name = "reference_ranges",
    uniqueConstraints = @UniqueConstraint(name = "uk_ref_range_type_param", columnNames = {"test_type", "parameter_name"})
)
public class ReferenceRange {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "test_type", nullable = false, length = 64)
    private String testType;

    @Column(name = "parameter_name", nullable = false, length = 64)
    private String parameterName;

    @Column(name = "unit", nullable = false, length = 32)
    private String unit;

    @Column(name = "normal_low")
    private Double normalLow;

    @Column(name = "normal_high")
    private Double normalHigh;

    @Column(name = "critical_low")
    private Double criticalLow;

    @Column(name = "critical_high")
    private Double criticalHigh;

    protected ReferenceRange() {
    }

    public ReferenceRange(String testType, String parameterName, String unit,
                          Double normalLow, Double normalHigh, Double criticalLow, Double criticalHigh) {
        this.testType = testType;
        this.parameterName = parameterName;
        this.unit = unit;
        this.normalLow = normalLow;
        this.normalHigh = normalHigh;
        this.criticalLow = criticalLow;
        this.criticalHigh = criticalHigh;
    }

    public Long getId() { return id; }
    public String getTestType() { return testType; }
    public String getParameterName() { return parameterName; }
    public String getUnit() { return unit; }
    public Double getNormalLow() { return normalLow; }
    public Double getNormalHigh() { return normalHigh; }
    public Double getCriticalLow() { return criticalLow; }
    public Double getCriticalHigh() { return criticalHigh; }
}
