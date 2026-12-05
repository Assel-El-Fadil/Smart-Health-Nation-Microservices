package com.g1.msfacturationamo.outbox;

import com.g1.msfacturationamo.config.FacturationKafkaProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** Unit tests for {@link OutboxRelayScheduler}. */
@ExtendWith(MockitoExtension.class)
class OutboxRelaySchedulerTest {

    @Mock
    private OutboxEventRepository repository;

    @Mock
    private KafkaTemplate<String, String> kafkaTemplate;

    private OutboxRelayScheduler scheduler;

    @BeforeEach
    void setUp() {
        TransactionTemplate inlineTx = new TransactionTemplate() {
            @Override
            public <T> T execute(TransactionCallback<T> action) {
                return action.doInTransaction(null);
            }
        };
        FacturationKafkaProperties properties = new FacturationKafkaProperties(
                true,
                new FacturationKafkaProperties.Topics("fse.validee", "paiement.ordonne", "paiement.ordonne.DLT", 1, 1),
                new FacturationKafkaProperties.Relay(1000L, 50, 2000L));
        scheduler = new OutboxRelayScheduler(repository, kafkaTemplate, inlineTx, properties);
    }

    @Test
    void doesNothingWhenNoUnpublishedEventsExist() {
        when(repository.claimUnpublished(50)).thenReturn(List.of());

        int count = scheduler.pollOnce();

        assertThat(count).isZero();
        verifyNoInteractions(kafkaTemplate);
        verify(repository, never()).saveAll(any());
    }

    @Test
    @SuppressWarnings("unchecked")
    void marksPublishedAtWhenKafkaAckSucceeds() {
        OutboxEvent event = OutboxEvent.of(
                "FsePharmacy", "FSE-PH-1", "fse.validee", 1, "{\"fse_id\":\"FSE-PH-1\"}");
        when(repository.claimUnpublished(50)).thenReturn(List.of(event));
        CompletableFuture<SendResult<String, String>> okFuture =
                CompletableFuture.completedFuture(mock(SendResult.class));
        when(kafkaTemplate.send("fse.validee", "FSE-PH-1", event.getPayload())).thenReturn(okFuture);

        int count = scheduler.pollOnce();

        assertThat(count).isEqualTo(1);
        assertThat(event.getPublishedAt()).isNotNull();
        assertThat(event.getAttempts()).isZero();
        assertThat(event.getLastError()).isNull();
        verify(repository).saveAll(List.of(event));
    }

    @Test
    void incrementsAttemptsAndStoresTruncatedErrorWhenKafkaFails() {
        OutboxEvent event = OutboxEvent.of(
                "FsePharmacy", "FSE-PH-2", "fse.validee", 1, "{\"fse_id\":\"FSE-PH-2\"}");
        when(repository.claimUnpublished(50)).thenReturn(List.of(event));
        CompletableFuture<SendResult<String, String>> failed = new CompletableFuture<>();
        failed.completeExceptionally(new RuntimeException("Broker unavailable: " + "x".repeat(600)));
        when(kafkaTemplate.send(eq("fse.validee"), eq("FSE-PH-2"), any())).thenReturn(failed);

        int count = scheduler.pollOnce();

        assertThat(count).isZero();
        assertThat(event.getPublishedAt()).isNull();
        assertThat(event.getAttempts()).isEqualTo(1);
        assertThat(event.getLastError())
                .startsWith("RuntimeException: Broker unavailable:")
                .hasSize(500);
        verify(repository).saveAll(List.of(event));
    }
}
