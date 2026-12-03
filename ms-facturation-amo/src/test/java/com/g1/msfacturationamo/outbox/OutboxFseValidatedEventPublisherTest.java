package com.g1.msfacturationamo.outbox;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.g1.msfacturationamo.web.dto.FseValidatedEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.LoggerFactory;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

/** Unit tests for {@link OutboxFseValidatedEventPublisher}. */
@ExtendWith(MockitoExtension.class)
class OutboxFseValidatedEventPublisherTest {

    @Mock
    private OutboxEventRepository repository;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @AfterEach
    void clearTx() {
        TransactionSynchronizationManager.setActualTransactionActive(false);
    }

    @Test
    void rejectsCallOutsideTransaction() {
        TransactionSynchronizationManager.setActualTransactionActive(false);
        OutboxFseValidatedEventPublisher publisher =
                new OutboxFseValidatedEventPublisher(repository, objectMapper);

        FseValidatedEvent event = new FseValidatedEvent(
                "FSE-1", "INS-MA-2026-77120345", "DISP-1", "corr-1");

        assertThatThrownBy(() -> publisher.publish(event))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("transaction");
        verifyNoInteractions(repository);
    }

    @Test
    void savesOutboxRowInsideActiveTransactionWithoutLoggingPii() throws Exception {
        TransactionSynchronizationManager.setActualTransactionActive(true);
        OutboxFseValidatedEventPublisher publisher =
                new OutboxFseValidatedEventPublisher(repository, objectMapper);

        Logger logger = (Logger) LoggerFactory.getLogger(OutboxFseValidatedEventPublisher.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);

        String sensitiveIns = "INS-MA-SENSITIVE-999";
        FseValidatedEvent event = new FseValidatedEvent(
                "FSE-PH-2026-00417",
                sensitiveIns,
                "DISP-2026-00417",
                "corr-123",
                "INPE-PH-00881",
                LocalDate.of(2026, 11, 28),
                new BigDecimal("24.50"),
                "PHARMACY");

        try {
            publisher.publish(event);
        } finally {
            logger.detachAppender(appender);
            appender.stop();
        }

        ArgumentCaptor<OutboxEvent> captor = ArgumentCaptor.forClass(OutboxEvent.class);
        verify(repository).save(captor.capture());

        OutboxEvent saved = captor.getValue();
        assertThat(saved.getId()).isNotNull();
        assertThat(saved.getAggregateType()).isEqualTo("FsePharmacy");
        assertThat(saved.getAggregateId()).isEqualTo("FSE-PH-2026-00417");
        assertThat(saved.getEventType()).isEqualTo("fse.validee");
        assertThat(saved.getVersion()).isEqualTo(1);
        assertThat(saved.getPublishedAt()).isNull();
        assertThat(saved.getAttempts()).isZero();

        JsonNode payload = objectMapper.readTree(saved.getPayload());
        assertThat(payload.get("event_id").asText()).isNotBlank();
        assertThat(payload.get("type").asText()).isEqualTo("fse.validee");
        assertThat(payload.get("version").asInt()).isEqualTo(1);
        assertThat(payload.get("fse_id").asText()).isEqualTo("FSE-PH-2026-00417");
        assertThat(payload.get("inpe").asText()).isEqualTo("INPE-PH-00881");
        assertThat(payload.get("date_soins").asText()).isEqualTo("2026-11-28");
        assertThat(payload.get("montant_total").decimalValue()).isEqualByComparingTo("24.50");
        assertThat(payload.get("type_fse").asText()).isEqualTo("PHARMACY");
        assertThat(payload.get("correlation_id").asText()).isEqualTo("corr-123");

        String logs = appender.list.stream()
                .map(ILoggingEvent::getFormattedMessage)
                .reduce("", (a, b) -> a + "\n" + b);
        assertThat(logs).doesNotContain(sensitiveIns).doesNotContain("24.50");
    }
}
