package ma.healthnation.pharmacy.integration;

import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import ma.healthnation.pharmacy.repository.DispensationOutboxRepository;
import ma.healthnation.pharmacy.repository.DispensationOutboxRepository.Event;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

@Component
class DispensationPublisher {
    private static final Logger LOG = LoggerFactory.getLogger(DispensationPublisher.class);

    private final DispensationOutboxRepository outbox;
    private final TransactionTemplate transaction;
    private final KafkaTemplate<String, String> kafka;
    private final String topic;

    DispensationPublisher(DispensationOutboxRepository outbox, TransactionTemplate transaction,
                          KafkaTemplate<String, String> kafka,
                          @Value("${PHARMACY_DISPENSATION_TOPIC:g2.dispensation.completed}") String topic) {
        this.outbox = outbox;
        this.transaction = transaction;
        this.kafka = kafka;
        this.topic = topic;
    }

    @Scheduled(fixedDelayString = "${pharmacy.dispensation.publish-delay-ms:1000}")
    void publishPending() {
        transaction.executeWithoutResult(ignored -> outbox.lockNext().ifPresent(this::publish));
    }

    private void publish(Event event) {
        try {
            kafka.send(topic, event.prescriptionRef(), event.payload()).get(6, TimeUnit.SECONDS);
        } catch (InterruptedException failure) {
            Thread.currentThread().interrupt();
            outbox.defer(event.id());
            return;
        } catch (ExecutionException | TimeoutException | org.springframework.kafka.KafkaException
                 | org.apache.kafka.common.KafkaException failure) {
            LOG.warn("Publication de la délivrance {} à reprendre ({})", event.id(),
                    failure.getClass().getSimpleName());
            outbox.defer(event.id());
            return;
        }
        outbox.markPublished(event.id());
    }
}
