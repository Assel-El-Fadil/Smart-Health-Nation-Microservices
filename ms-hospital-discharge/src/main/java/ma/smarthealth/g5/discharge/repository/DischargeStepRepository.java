package ma.smarthealth.g5.discharge.repository;

import ma.smarthealth.g5.discharge.domain.DischargeStepStatus;
import ma.smarthealth.g5.discharge.domain.DischargeStepType;
import ma.smarthealth.g5.discharge.entity.DischargeStep;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface DischargeStepRepository extends JpaRepository<DischargeStep, Long> {
    List<DischargeStep> findAllByDischarge_Id(Long dischargeId);
    Optional<DischargeStep> findByDischarge_IdAndStepType(Long dischargeId, DischargeStepType stepType);
    boolean existsByDischarge_IdAndStepType(Long dischargeId, DischargeStepType stepType);
    long countByDischarge_IdAndStatus(Long dischargeId, DischargeStepStatus status);
}

