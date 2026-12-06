package ma.smarthealth.g5.portal.exchange;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ExchangeRequestEventRepository extends JpaRepository<ExchangeRequestEvent, Long> {
    List<ExchangeRequestEvent> findByRequestIdOrderByCreatedAtAscIdAsc(Long requestId);
}
