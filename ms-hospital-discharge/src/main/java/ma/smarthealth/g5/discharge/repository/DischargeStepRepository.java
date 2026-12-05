package ma.smarthealth.g5.discharge.repository;

import ma.smarthealth.g5.discharge.domain.DischargeStep;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface DischargeStepRepository extends JpaRepository<DischargeStep, Long> {

    List<DischargeStep> findByDischargeIdOrderByIdAsc(Long dischargeId);
}
