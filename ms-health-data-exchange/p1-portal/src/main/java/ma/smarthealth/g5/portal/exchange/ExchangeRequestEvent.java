package ma.smarthealth.g5.portal.exchange;

import java.time.Instant;

public record ExchangeRequestEvent(
        String eventType,
        String actorId,
        String details,
        Instant createdAt) {
}
