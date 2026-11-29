package com.g1.msfacturationamo.outbox;

import com.g1.msfacturationamo.config.FacturationKafkaProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Scheduled outbox relay: polls unpublished rows from {@code outbox_event}
 * using {@code FOR UPDATE SKIP LOCKED}, publishes synchronously to Kafka
 * (waiting for broker ack), and marks {@code published_at}.
 *
 * <p>Guarantees at-least-once delivery: if the broker is unavailable or ack fails,
 * {@code attempts} and {@code last_error} are updated and the row remains
 * unpublished for retry on a later poll.
 */
public class OutboxRelayScheduler {

    private static final Logger log = LoggerFactory.getLogger(OutboxRelayScheduler.class);
    private static final int MAX_ERROR_LENGTH = 500;

    private final OutboxEventRepository repository;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final TransactionTemplate transactionTemplate;
    private final String fseValideeTopic;
    private final int batchSize;
    private final long sendTimeoutMs;

    public OutboxRelayScheduler(
            OutboxEventRepository repository,
            KafkaTemplate<String, String> kafkaTemplate,
            TransactionTemplate transactionTemplate,
            FacturationKafkaProperties properties) {
        this.repository = repository;
        this.kafkaTemplate = kafkaTemplate;
        this.transactionTemplate = transactionTemplate;
        this.fseValideeTopic = properties.topics().fseValidee();
        this.batchSize = properties.relay().batchSize();
        this.sendTimeoutMs = properties.relay().sendTimeoutMs();
    }

    @Scheduled(fixedDelayString = "${facturation.kafka.relay.fixed-delay-ms:1000}")
    public void scheduledPoll() {
        pollOnce();
    }

    /**
     * Claims up to {@code batchSize} unpublished events in a transaction and publishes each
     * to Kafka, waiting for the broker acknowledgement before setting {@code published_at}.
     *
     * @return number of events successfully published in this cycle
     */
    public int pollOnce() {
        Integer published = transactionTemplate.execute(status -> processBatch());
        return published == null ? 0 : published;
    }

    private int processBatch() {
        List<OutboxEvent> batch = repository.claimUnpublished(batchSize);
        if (batch.isEmpty()) {
            return 0;
        }

        int publishedCount = 0;
        for (OutboxEvent event : batch) {
            try {
                String topic = resolveTopic(event.getEventType());
                kafkaTemplate.send(topic, event.getAggregateId(), event.getPayload())
                        .get(sendTimeoutMs, TimeUnit.MILLISECONDS);
                event.setPublishedAt(Instant.now());
                event.setLastError(null);
                publishedCount++;
                log.info("event_id={} type={} aggregate_id={} outbox_relay=PUBLISHED attempts={}",
                        event.getId(), event.getEventType(), event.getAggregateId(), event.getAttempts());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                recordFailure(event, e);
                break;
            } catch (Exception e) {
                recordFailure(event, e);
            }
        }
        repository.saveAll(batch);
        return publishedCount;
    }

    private String resolveTopic(String eventType) {
        if (FseValidatedEventEnvelope.EVENT_TYPE.equals(eventType)) {
            return fseValideeTopic;
        }
        return eventType;
    }

    private static void recordFailure(OutboxEvent event, Exception error) {
        Throwable cause = error.getCause() != null ? error.getCause() : error;
        int nextAttempt = event.getAttempts() + 1;
        event.setAttempts(nextAttempt);
        String summary = cause.getClass().getSimpleName()
                + (cause.getMessage() != null ? ": " + cause.getMessage() : "");
        if (summary.length() > MAX_ERROR_LENGTH) {
            summary = summary.substring(0, MAX_ERROR_LENGTH);
        }
        event.setLastError(summary);
        log.warn("event_id={} type={} aggregate_id={} outbox_relay=FAILED attempts={} error={}",
                event.getId(), event.getEventType(), event.getAggregateId(),
                nextAttempt, cause.getClass().getSimpleName());
    }
}
