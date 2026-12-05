package com.g1.msfacturationamo.payment;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.g1.msfacturationamo.entity.FsePharmacy;
import com.g1.msfacturationamo.entity.FseConsultation;
import com.g1.msfacturationamo.repository.FsePharmacyRepository;
import com.g1.msfacturationamo.repository.FseConsultationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.LoggerFactory;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** Unit tests for {@link PaymentProcessingService}. */
@ExtendWith(MockitoExtension.class)
class PaymentProcessingServiceTest {

    @Mock
    private FsePharmacyRepository fseRepository;
    @Mock
    private FseConsultationRepository consultationRepository;
    @Mock
    private ProcessedEventRepository processedEventRepository;
    @Mock
    private PaymentTraceRepository paymentTraceRepository;

    private PaymentProcessingService service;

    @BeforeEach
    void setUp() {
        service = new PaymentProcessingService(
                fseRepository, consultationRepository, processedEventRepository, paymentTraceRepository);
        lenient().when(processedEventRepository.insertIgnore(any(), any(), any())).thenReturn(1);
        lenient().when(paymentTraceRepository.existsByPaymentReference(any())).thenReturn(false);
        lenient().when(paymentTraceRepository.insertIgnore(any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(1);
    }

    @Test
    void processesValidPaidEvent() {
        FsePharmacy fse = fseWithStatus("FSE-1", "VALIDEE");
        when(fseRepository.findByFseId("FSE-1")).thenReturn(Optional.of(fse));
        PaymentOrderedEvent event = paymentEvent("FSE-1", "PAY-1", "PAID", null);

        service.process(event);

        assertThat(fse.getStatutFse()).isEqualTo("PAID");
        verify(paymentTraceRepository).insertIgnore(
                eq("FSE-1"), eq("PAY-1"), eq("PAID"), eq(new BigDecimal("20.00")),
                eq(null), eq(event.eventId()), any(Instant.class));
        verify(fseRepository).save(fse);
    }

    @Test
    void recordsPaymentForValidatedConsultation() {
        FseConsultation consultation = new FseConsultation();
        consultation.setStatutFse("VALIDEE");
        when(consultationRepository.findByFseId("FSE-CONS-1")).thenReturn(Optional.of(consultation));
        PaymentOrderedEvent event = paymentEvent("FSE-CONS-1", "PAY-CONS-1", "PAID", null);

        service.process(event);

        assertThat(consultation.getStatutFse()).isEqualTo("PAID");
        verify(consultationRepository).save(consultation);
        verify(paymentTraceRepository).insertIgnore(
                eq("FSE-CONS-1"), eq("PAY-CONS-1"), eq("PAID"), eq(new BigDecimal("20.00")),
                eq(null), eq(event.eventId()), any(Instant.class));
    }

    @Test
    void processesValidRejectedEvent() {
        FsePharmacy fse = fseWithStatus("FSE-2", "VALIDEE");
        when(fseRepository.findByFseId("FSE-2")).thenReturn(Optional.of(fse));
        PaymentOrderedEvent event = paymentEvent("FSE-2", "PAY-2", "REJECTED", "RIB invalide");

        service.process(event);

        assertThat(fse.getStatutFse()).isEqualTo("REJECTED");
        verify(paymentTraceRepository).insertIgnore(
                eq("FSE-2"), eq("PAY-2"), eq("REJECTED"), eq(new BigDecimal("20.00")),
                eq("RIB invalide"), eq(event.eventId()), any(Instant.class));
        verify(fseRepository).save(fse);
    }

    @Test
    void ignoresDuplicateEventIdWithoutTouchingFseOrTrace() {
        when(processedEventRepository.insertIgnore(any(), any(), any())).thenReturn(0);

        service.process(paymentEvent("FSE-1", "PAY-1", "PAID", null));

        verifyNoInteractions(fseRepository, paymentTraceRepository);
    }

    @Test
    void ignoresDuplicatePaymentReferenceWithoutTouchingFse() {
        FsePharmacy fse = fseWithStatus("FSE-1", "VALIDEE");
        when(fseRepository.findByFseId("FSE-1")).thenReturn(Optional.of(fse));
        when(paymentTraceRepository.existsByPaymentReference("PAY-DUP")).thenReturn(true);

        service.process(paymentEvent("FSE-1", "PAY-DUP", "PAID", null));

        assertThat(fse.getStatutFse()).isEqualTo("VALIDEE");
        verify(paymentTraceRepository, never()).insertIgnore(any(), any(), any(), any(), any(), any(), any());
        verify(fseRepository, never()).save(any());
    }

    @Test
    void throwsUnknownFseExceptionForMissingFse() {
        when(fseRepository.findByFseId("FSE-MISSING")).thenReturn(Optional.empty());
        PaymentOrderedEvent event = paymentEvent("FSE-MISSING", "PAY-3", "PAID", null);

        assertThatThrownBy(() -> service.process(event))
                .isInstanceOf(UnknownFseException.class)
                .hasMessageContaining("FSE-MISSING");
        verifyNoInteractions(paymentTraceRepository);
    }

    @Test
    void ignoresIllegalTransitionWithWarningAndLeavesFseUntouched() {
        FsePharmacy fse = fseWithStatus("FSE-4", "PAID");
        when(fseRepository.findByFseId("FSE-4")).thenReturn(Optional.of(fse));

        Logger logger = (Logger) LoggerFactory.getLogger(PaymentProcessingService.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        try {
            service.process(paymentEvent("FSE-4", "PAY-4", "REJECTED", "Too late"));
        } finally {
            logger.detachAppender(appender);
            appender.stop();
        }

        assertThat(fse.getStatutFse()).isEqualTo("PAID");
        verify(paymentTraceRepository, never()).insertIgnore(any(), any(), any(), any(), any(), any(), any());
        verify(fseRepository, never()).save(any());
        assertThat(appender.list)
                .anyMatch(e -> e.getLevel() == Level.WARN && e.getFormattedMessage().contains("illegal_transition=IGNORED"));
    }

    @Test
    void rejectsMissingRequiredFields() {
        PaymentOrderedEvent invalidStatus = paymentEvent("FSE-5", "PAY-5", "UNKNOWN", null);
        assertThatThrownBy(() -> service.process(invalidStatus))
                .isInstanceOf(InvalidPaymentEventException.class);
        verifyNoInteractions(processedEventRepository, fseRepository, paymentTraceRepository);
    }

    private static FsePharmacy fseWithStatus(String fseId, String status) {
        FsePharmacy fse = new FsePharmacy();
        fse.setFseId(fseId);
        fse.setStatutFse(status);
        fse.setIns("INS-MA-2026-SENSITIVE");
        return fse;
    }

    private static PaymentOrderedEvent paymentEvent(String fseId, String payRef, String status, String motif) {
        return new PaymentOrderedEvent(
                UUID.randomUUID(),
                "paiement.ordonne",
                1,
                Instant.now(),
                fseId,
                payRef,
                status,
                new BigDecimal("20.00"),
                motif);
    }
}
