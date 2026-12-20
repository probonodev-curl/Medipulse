package com.medipulse.model;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "patients", indexes = @Index(name = "idx_patients_code", columnList = "anonymized_code"))
public class Patient {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "anonymized_code", nullable = false, unique = true, length = 64)
    private String anonymizedCode;

    @Column(name = "age_group", nullable = false, length = 32)
    private String ageGroup;

    @Column(name = "sex", nullable = false, length = 16)
    private String sex;

    @Version
    @Column(name = "version", nullable = false)
    private Long version = 0L;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @OneToMany(mappedBy = "patient", fetch = FetchType.LAZY)
    private List<LabReport> reports = new ArrayList<>();

    protected Patient() {
    }

    public Patient(String anonymizedCode, String ageGroup, String sex) {
        this.anonymizedCode = anonymizedCode;
        this.ageGroup = ageGroup;
        this.sex = sex;
        this.createdAt = Instant.now();
    }

    public Long getId() { return id; }
    public String getAnonymizedCode() { return anonymizedCode; }
    public String getAgeGroup() { return ageGroup; }
    public String getSex() { return sex; }
    public Long getVersion() { return version; }
    public Instant getCreatedAt() { return createdAt; }
    public List<LabReport> getReports() { return reports; }
}
