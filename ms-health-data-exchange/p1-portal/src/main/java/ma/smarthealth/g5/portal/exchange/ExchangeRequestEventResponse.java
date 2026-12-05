package ma.smarthealth.g5.portal.exchange;

import java.time.Instant;

public record ExchangeRequestEventResponse(
        Long id, Long requestId, String eventType, String actorId, String details, Instant createdAt) {
    public static ExchangeRequestEventResponse from(ExchangeRequestEvent event) {
        return new ExchangeRequestEventResponse(
                event.id(), event.requestId(), event.eventType(), event.actorId(), event.details(), event.createdAt());
    }
}
