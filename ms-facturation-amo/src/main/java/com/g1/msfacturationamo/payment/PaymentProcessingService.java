package com.g1.msfacturationamo.payment;

import com.g1.msfacturationamo.entity.FsePharmacy;
import com.g1.msfacturationamo.entity.FseConsultation;
import com.g1.msfacturationamo.repository.FseConsultationRepository;
import com.g1.msfacturationamo.repository.FsePharmacyRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

/**
 * Transactional, idempotent processor for {@code paiement.ordonne} events.
 *
 * <p>In ONE transaction:
 * <ol>
 *   <li>Insert {@code event_id} into {@code processed_event} ({@code ON CONFLICT DO NOTHING}).</li>
 *   <li>Load the target pharmacy or consultation FSE; if unknown, throw {@link UnknownFseException} (rolls back {@code processed_event} -> retry -> DLT).</li>
 *   <li>Ignore duplicate {@code payment_reference} without touching FSE status.</li>
 *   <li>Ignore illegal status transitions with a {@code WARN} log (keeping {@code processed_event}).</li>
 *   <li>Insert {@code payment_trace} and update the FSE status to {@code PAID} or {@code REJECTED}.</li>
 * </ol>
 */
public class PaymentProcessingService {

    private static final Logger log = LoggerFactory.getLogger(PaymentProcessingService.class);
    private static final String DEFAULT_EVENT_TYPE = "paiement.ordonne";

    private final FsePharmacyRepository fseRepository;
    private final FseConsultationRepository consultationRepository;
    private final ProcessedEventRepository processedEventRepository;
    private final PaymentTraceRepository paymentTraceRepository;

    public PaymentProcessingService(
            FsePharmacyRepository fseRepository,
            FseConsultationRepository consultationRepository,
            ProcessedEventRepository processedEventRepository,
            PaymentTraceRepository paymentTraceRepository) {
        this.fseRepository = fseRepository;
        this.consultationRepository = consultationRepository;
        this.processedEventRepository = processedEventRepository;
        this.paymentTraceRepository = paymentTraceRepository;
    }

    @Transactional
    public void process(PaymentOrderedEvent event) {
        validateRequiredFields(event);

        Instant now = Instant.now();
        String eventType = (event.type() == null || event.type().isBlank())
                ? DEFAULT_EVENT_TYPE
                : event.type();

        int insertedEvent = processedEventRepository.insertIgnore(event.eventId(), eventType, now);
        if (insertedEvent == 0) {
            log.info("event_id={} fse_id={} duplicate_event=IGNORED", event.eventId(), event.fseId());
            return;
        }

        FsePharmacy fse = fseRepository.findByFseId(event.fseId()).orElse(null);
        FseConsultation consultation = fse == null
                ? consultationRepository.findByFseId(event.fseId())
                        .orElseThrow(() -> new UnknownFseException(event.fseId()))
                : null;
        String currentStatus = fse != null ? fse.getStatutFse() : consultation.getStatutFse();

        if (paymentTraceRepository.existsByPaymentReference(event.paymentReference())) {
            log.info("event_id={} fse_id={} payment_reference={} duplicate_payment_reference=IGNORED",
                    event.eventId(), event.fseId(), event.paymentReference());
            return;
        }

        if (!FseStatusTransition.canTransition(currentStatus, event.status())) {
            log.warn("event_id={} fse_id={} current_status={} target_status={} illegal_transition=IGNORED",
                    event.eventId(), event.fseId(), currentStatus, event.status());
            return;
        }

        int insertedTrace = paymentTraceRepository.insertIgnore(
                event.fseId(),
                event.paymentReference(),
                event.status(),
                event.montant(),
                event.motif(),
                event.eventId(),
                now);
        if (insertedTrace == 0) {
            log.info("event_id={} fse_id={} payment_reference={} duplicate_payment_reference=IGNORED",
                    event.eventId(), event.fseId(), event.paymentReference());
            return;
        }

        if (fse != null) {
            fse.setStatutFse(event.status());
            fse.setUpdatedAt(now);
            fseRepository.save(fse);
        } else {
            consultation.setStatutFse(event.status());
            consultationRepository.save(consultation);
        }

        log.info("event_id={} fse_id={} payment_reference={} status={} payment_processed=OK",
                event.eventId(), event.fseId(), event.paymentReference(), event.status());
    }

    private static void validateRequiredFields(PaymentOrderedEvent event) {
        if (event == null) {
            throw new InvalidPaymentEventException("Payment event must not be null");
        }
        if (event.eventId() == null) {
            throw new InvalidPaymentEventException("event_id is required");
        }
        if (event.fseId() == null || event.fseId().isBlank()) {
            throw new InvalidPaymentEventException("fse_id is required");
        }
        if (event.paymentReference() == null || event.paymentReference().isBlank()) {
            throw new InvalidPaymentEventException("payment_reference is required");
        }
        if (!FseStatusTransition.isValidPaymentTarget(event.status())) {
            throw new InvalidPaymentEventException("Unsupported payment status: " + event.status());
        }
    }
}
