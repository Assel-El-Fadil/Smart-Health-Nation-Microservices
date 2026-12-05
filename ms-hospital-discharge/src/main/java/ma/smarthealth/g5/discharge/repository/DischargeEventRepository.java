package ma.smarthealth.g5.discharge.repository;

import ma.smarthealth.g5.discharge.entity.DischargeEvent;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DischargeEventRepository extends JpaRepository<DischargeEvent, Long> {
    Page<DischargeEvent> findAllByDischarge_IdOrderByCreatedAtDescIdDesc(Long dischargeId, Pageable pageable);
    Page<DischargeEvent> findAllByDischarge_IdAndEventTypeOrderByCreatedAtDescIdDesc(Long dischargeId, String eventType, Pageable pageable);
}

