package com.medipulse.repository;

import com.medipulse.model.Patient;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PatientRepository extends JpaRepository<Patient, Long> {
    Optional<Patient> findByAnonymizedCode(String anonymizedCode);
}
