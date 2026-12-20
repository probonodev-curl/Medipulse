package com.medipulse.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.medipulse.model.LabReport;
import com.medipulse.model.Patient;
import com.medipulse.model.ReportStatus;
import com.medipulse.model.ResultFlag;
import com.medipulse.model.TestResult;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.context.ActiveProfiles;

@DataJpaTest
@ActiveProfiles("test")
class LabReportRepositoryTest {

    @Autowired
    private PatientRepository patientRepository;

    @Autowired
    private LabReportRepository reportRepository;

    @Autowired
    private EntityManager entityManager;

    @Test
    void fetchesPaginatedReportsWithEntityGraphAndEnforcesOptimisticLocking() {
        Patient patient = patientRepository.save(new Patient("SYN-PAT-99", "30-40", "M"));
        for (int i = 0; i < 3; i++) {
            LabReport r = new LabReport(
                "MP-T" + i, patient, "CBC", Instant.now().plusSeconds(i),
                ReportStatus.PROCESSED, ResultFlag.NORMAL
            );
            r.addResult(new TestResult("HEMOGLOBIN", 14.0, "g/dL", 12.0, 17.5, ResultFlag.NORMAL));
            reportRepository.save(r);
        }
        entityManager.flush();
        entityManager.clear();

        Page<LabReport> page = reportRepository.findByPatientCodeWithDetails("SYN-PAT-99", PageRequest.of(0, 2));
        assertThat(page.getTotalElements()).isEqualTo(3);
        assertThat(page.getContent()).hasSize(2);
        assertThat(page.getContent().get(0).getResults()).hasSize(1);
        assertThat(page.getContent().get(0).getPatient().getAnonymizedCode()).isEqualTo("SYN-PAT-99");

        // Verify @Version optimistic locking rejects stale updates
        LabReport first = reportRepository.findByTrackingId("MP-T0").orElseThrow();
        entityManager.detach(first);

        LabReport latest = reportRepository.findByTrackingId("MP-T0").orElseThrow();
        latest.setStatus(ReportStatus.SUMMARIZED);
        reportRepository.saveAndFlush(latest);

        first.setStatus(ReportStatus.FAILED);
        assertThatThrownBy(() -> reportRepository.saveAndFlush(first))
            .isInstanceOf(ObjectOptimisticLockingFailureException.class);
    }
}
