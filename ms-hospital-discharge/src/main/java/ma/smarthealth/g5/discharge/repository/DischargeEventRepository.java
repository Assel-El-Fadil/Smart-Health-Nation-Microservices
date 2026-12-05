package ma.smarthealth.g5.discharge.repository;

import ma.smarthealth.g5.discharge.domain.DischargeEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface DischargeEventRepository extends JpaRepository<DischargeEvent, Long> {

    List<DischargeEvent> findByDischargeIdOrderByCreatedAtDesc(Long dischargeId);
}
