package com.g1.msfacturationamo.payment;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;

/**
 * Kafka listener for {@code paiement.ordonne} (consumer group {@code ms-facturation-amo}).
 * Parses JSON manually so malformed payloads and unknown {@code fse_id} both flow through
 * the configured retry-with-backoff + {@code paiement.ordonne.DLT} error handler.
 */
public class PaymentOrderedConsumer {

    private static final Logger log = LoggerFactory.getLogger(PaymentOrderedConsumer.class);

    private final PaymentProcessingService processingService;
    private final ObjectMapper objectMapper;

    public PaymentOrderedConsumer(PaymentProcessingService processingService, ObjectMapper baseMapper) {
        this.processingService = processingService;
        this.objectMapper = baseMapper.copy().registerModule(new JavaTimeModule());
    }

    @KafkaListener(
            topics = "${facturation.kafka.topics.paiement-ordonne:paiement.ordonne}",
            groupId = "${spring.kafka.consumer.group-id:ms-facturation-amo}")
    public void onMessage(String rawPayload) {
        if (rawPayload == null || rawPayload.isBlank()) {
            log.warn("paiement_ordonne=EMPTY_PAYLOAD action=RETRY_DLT");
            throw new InvalidPaymentEventException("Empty paiement.ordonne payload");
        }

        PaymentOrderedEvent event;
        try {
            event = objectMapper.readValue(rawPayload, PaymentOrderedEvent.class);
        } catch (JsonProcessingException e) {
            log.warn("paiement_ordonne=MALFORMED_JSON action=RETRY_DLT");
            throw new InvalidPaymentEventException("Malformed paiement.ordonne JSON", e);
        }

        processingService.process(event);
    }
}
