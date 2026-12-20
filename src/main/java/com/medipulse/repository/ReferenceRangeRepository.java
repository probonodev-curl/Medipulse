package com.medipulse.repository;

import com.medipulse.model.ReferenceRange;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReferenceRangeRepository extends JpaRepository<ReferenceRange, Long> {
    Optional<ReferenceRange> findByTestTypeIgnoreCaseAndParameterNameIgnoreCase(String testType, String parameterName);
}
