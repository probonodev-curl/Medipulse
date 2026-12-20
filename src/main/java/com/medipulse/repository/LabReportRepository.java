package com.medipulse.repository;

import com.medipulse.model.LabReport;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface LabReportRepository extends JpaRepository<LabReport, Long> {

    @EntityGraph(attributePaths = {"patient", "results"})
    Optional<LabReport> findWithDetailsById(Long id);

    @EntityGraph(attributePaths = {"patient", "results"})
    Optional<LabReport> findWithDetailsByTrackingId(String trackingId);

    Optional<LabReport> findByTrackingId(String trackingId);

    /**
     * Fetches paginated reports for a patient while avoiding N+1 on patient and results.
     */
    @EntityGraph(attributePaths = {"patient", "results"})
    @Query("SELECT r FROM LabReport r WHERE r.patient.anonymizedCode = :code ORDER BY r.createdAt DESC")
    Page<LabReport> findByPatientCodeWithDetails(@Param("code") String anonymizedCode, Pageable pageable);
}
