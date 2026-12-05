package ma.smarthealth.g5.discharge.repository;

import ma.smarthealth.g5.discharge.domain.DischargeStatus;
import ma.smarthealth.g5.discharge.entity.DischargeWorkflow;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface DischargeWorkflowRepository extends JpaRepository<DischargeWorkflow, Long> {
    Optional<DischargeWorkflow> findByEncounterId(String encounterId);
    boolean existsByEncounterId(String encounterId);
    Page<DischargeWorkflow> findByPatientIns(String patientIns, Pageable pageable);
    Page<DischargeWorkflow> findByDoctorInpe(String doctorInpe, Pageable pageable);
    Page<DischargeWorkflow> findByHospitalIdAndStatus(String hospitalId, DischargeStatus status, Pageable pageable);
    Page<DischargeWorkflow> findByDoctorInpeAndHospitalId(String doctorInpe, String hospitalId, Pageable pageable);
    Page<DischargeWorkflow> findByDoctorInpeAndHospitalIdAndStatus(String doctorInpe, String hospitalId, DischargeStatus status, Pageable pageable);
}

