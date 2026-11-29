package com.g1.msfacturationamo.payment;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

/** Unit tests for {@link PaymentOrderedConsumer}. */
@ExtendWith(MockitoExtension.class)
class PaymentOrderedConsumerTest {

    @Mock
    private PaymentProcessingService processingService;

    private PaymentOrderedConsumer consumer;

    @BeforeEach
    void setUp() {
        consumer = new PaymentOrderedConsumer(processingService, new ObjectMapper());
    }

    @Test
    void deserialisesValidPayloadAndDelegatesToService() {
        UUID eventId = UUID.randomUUID();
        String json = """
                {
                  "event_id": "%s",
                  "type": "paiement.ordonne",
                  "version": 1,
                  "occurred_at": "2026-11-29T18:00:00Z",
                  "fse_id": "FSE-PH-2026-00417",
                  "payment_reference": "PAY-2026-991",
                  "status": "PAID",
                  "montant": 20.00,
                  "motif": null
                }
                """.formatted(eventId);

        consumer.onMessage(json);

        ArgumentCaptor<PaymentOrderedEvent> captor = ArgumentCaptor.forClass(PaymentOrderedEvent.class);
        verify(processingService).process(captor.capture());
        assertThat(captor.getValue().eventId()).isEqualTo(eventId);
        assertThat(captor.getValue().fseId()).isEqualTo("FSE-PH-2026-00417");
        assertThat(captor.getValue().paymentReference()).isEqualTo("PAY-2026-991");
        assertThat(captor.getValue().status()).isEqualTo("PAID");
        assertThat(captor.getValue().montant()).isEqualByComparingTo(new BigDecimal("20.00"));
    }

    @Test
    void malformedJsonThrowsInvalidPaymentEventException() {
        assertThatThrownBy(() -> consumer.onMessage("{not-valid-json"))
                .isInstanceOf(InvalidPaymentEventException.class);
        verifyNoInteractions(processingService);
    }

    @Test
    void blankPayloadThrowsInvalidPaymentEventException() {
        assertThatThrownBy(() -> consumer.onMessage("   "))
                .isInstanceOf(InvalidPaymentEventException.class);
        verifyNoInteractions(processingService);
    }
}
