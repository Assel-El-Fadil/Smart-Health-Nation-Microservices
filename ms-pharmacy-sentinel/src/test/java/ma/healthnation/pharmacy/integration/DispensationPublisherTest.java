package ma.healthnation.pharmacy.integration;

import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

import ma.healthnation.pharmacy.entity.PharmacySector;
import ma.healthnation.pharmacy.repository.DispensationOutboxRepository;
import ma.healthnation.pharmacy.repository.DispensationOutboxRepository.Event;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.springframework.core.io.ClassPathResource;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

class DispensationPublisherTest {
    private final DispensationOutboxRepository outbox = mock(DispensationOutboxRepository.class);
    private final TransactionTemplate tx = mock(TransactionTemplate.class);
    @SuppressWarnings("unchecked")
    private final KafkaTemplate<String, String> kafka = mock(KafkaTemplate.class);
    private final String topic = "g2.dispensation.completed";
    private final Event event = new Event(UUID.randomUUID(), "pres-108", "{}");

    @ParameterizedTest
    @EnumSource(PharmacySector.class)
    void retryPreservesTheOriginalPayloadKeyAndSector(PharmacySector sector) throws Exception {
        prepare();
        String payload = new ClassPathResource("medication-dispense-g1.json").getContentAsString(StandardCharsets.UTF_8);
        var queued = new Event(event.id(), "pres-108", sector, payload);
        when(outbox.lockNext()).thenReturn(Optional.of(queued));
        String privateTopic = "g2.dispensation.private.completed";
        String publicTopic = "g4.dispensation.public.completed";
        var publisher = new DispensationPublisher(outbox, tx, kafka, privateTopic, publicTopic);
        when(kafka.send(any(ProducerRecord.class)))
                .thenReturn(CompletableFuture.failedFuture(new IllegalStateException("offline")))
                .thenReturn(CompletableFuture.completedFuture(null));

        publisher.publishPending();
        verify(outbox).defer(queued.id());
        verify(outbox, never()).markPublished(any());
        publisher.publishPending();
        verify(outbox).markPublished(queued.id());
        var records = ArgumentCaptor.forClass(ProducerRecord.class);
        verify(kafka, times(2)).send(records.capture());
        for (var record : records.getAllValues()) {
            assertEquals(sector == PharmacySector.PUBLIC ? publicTopic : privateTopic, record.topic());
            assertEquals("pres-108", record.key());
            assertEquals(payload, record.value());
            assertEquals(sector.name(), new String(record.headers().lastHeader("pharmacy-sector").value(), StandardCharsets.UTF_8));
        }
    }

    @Test
    void usesPrescriptionKeyAndMarksOnlyAnAcknowledgedEventAsPublished() {
        prepare();
        var future = CompletableFuture.completedFuture(
                (org.springframework.kafka.support.SendResult<String, String>) null);
        when(kafka.send(topic, event.prescriptionRef(), event.payload())).thenReturn(future);

        new DispensationPublisher(outbox, tx, kafka, topic).publishPending();

        verify(kafka).send(topic, "pres-108", "{}");
        verify(outbox).markPublished(event.id());
        verify(outbox, never()).defer(any());
    }

    @Test
    void defersDeliveryFailureForRetry() {
        prepare();
        when(kafka.send(topic, event.prescriptionRef(), event.payload()))
                .thenReturn(CompletableFuture.failedFuture(new IllegalStateException("broker unavailable")));

        new DispensationPublisher(outbox, tx, kafka, topic).publishPending();

        verify(outbox).defer(event.id());
        verify(outbox, never()).markPublished(any());
    }

    private void prepare() {
        when(outbox.lockNext()).thenReturn(Optional.of(event));
        doAnswer(call -> {
            call.<Consumer<TransactionStatus>>getArgument(0).accept(null);
            return null;
        }).when(tx).executeWithoutResult(any());
    }
}
