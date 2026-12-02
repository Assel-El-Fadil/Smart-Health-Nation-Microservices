package com.g1.msfacturationamo.outbox;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.g1.msfacturationamo.integration.FseValidatedEventPublisher;
import com.g1.msfacturationamo.web.dto.FseValidatedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Outbox adapter: serialises the event envelope as JSONB and inserts it into
 * {@code outbox_event} within the caller's existing transaction.
 *
 * <p>This bean is active only when {@code facturation.kafka.enabled=true}
 * (see {@link com.g1.msfacturationamo.config.OutboxKafkaConfiguration}).
 * When disabled, {@link com.g1.msfacturationamo.integration.NoOpFseValidatedEventPublisher}
 * is used instead.
 *
 * <p><strong>Contract:</strong> the caller MUST already be inside an active transaction so
 * that the outbox insert and the FSE status update commit or roll back atomically.
 * A guard assertion is in place for early detection of mis-wiring.
 */
public class OutboxFseValidatedEventPublisher implements FseValidatedEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(OutboxFseValidatedEventPublisher.class);

    private final OutboxEventRepository repository;
    private final ObjectMapper mapper;

    public OutboxFseValidatedEventPublisher(OutboxEventRepository repository, ObjectMapper baseMapper) {
        this.repository = repository;
        // Use a dedicated mapper: ISO-8601 dates as strings, not timestamps.
        this.mapper = baseMapper.copy()
                .registerModule(new JavaTimeModule())
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
    }

    @Override
    public void publish(FseValidatedEvent event) {
        if (!TransactionSynchronizationManager.isActualTransactionActive()) {
            throw new IllegalStateException(
                    "OutboxFseValidatedEventPublisher.publish() must be called inside a transaction");
        }

        FseValidatedEventEnvelope envelope = FseValidatedEventEnvelope.from(event);
        String payload = serialise(envelope);

        OutboxEvent row = OutboxEvent.of(
                "CONSULTATION".equals(event.typeFse()) ? "FseConsultation" : "FsePharmacy",
                event.fseId(),
                FseValidatedEventEnvelope.EVENT_TYPE,
                FseValidatedEventEnvelope.EVENT_VERSION,
                payload
        );
        repository.save(row);

        // Log only non-PII fields: event_id, event_type, fse_id.
        log.info("event_id={} type={} aggregate_id={} outbox_insert=OK",
                row.getId(), row.getEventType(), row.getAggregateId());
    }

    private String serialise(FseValidatedEventEnvelope envelope) {
        try {
            return mapper.writeValueAsString(envelope);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Failed to serialise outbox event envelope", e);
        }
    }
}
