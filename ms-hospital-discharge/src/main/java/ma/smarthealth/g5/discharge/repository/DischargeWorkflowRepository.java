package ma.smarthealth.g5.discharge.repository;

import ma.smarthealth.g5.discharge.domain.DischargeStatus;
import ma.smarthealth.g5.discharge.domain.DischargeWorkflow;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface DischargeWorkflowRepository extends JpaRepository<DischargeWorkflow, Long> {

    Optional<DischargeWorkflow> findByEncounterId(String encounterId);

    boolean existsByEncounterId(String encounterId);

    List<DischargeWorkflow> findByHospitalIdAndStatusOrderByUpdatedAtDesc(String hospitalId, DischargeStatus status);

    List<DischargeWorkflow> findByHospitalIdOrderByUpdatedAtDesc(String hospitalId);

    List<DischargeWorkflow> findByPatientInsOrderByUpdatedAtDesc(String patientIns);
}
