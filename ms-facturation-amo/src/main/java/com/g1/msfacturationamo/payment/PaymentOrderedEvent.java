package com.g1.msfacturationamo.payment;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Inbound event contract consumed from the {@code paiement.ordonne} Kafka topic.
 */
public record PaymentOrderedEvent(
        @JsonProperty("event_id") UUID eventId,
        @JsonProperty("type") String type,
        @JsonProperty("version") Integer version,
        @JsonProperty("occurred_at") Instant occurredAt,
        @JsonProperty("fse_id") String fseId,
        @JsonProperty("payment_reference") String paymentReference,
        @JsonProperty("status") String status,
        @JsonProperty("montant") BigDecimal montant,
        @JsonProperty("motif") String motif
) {
}
