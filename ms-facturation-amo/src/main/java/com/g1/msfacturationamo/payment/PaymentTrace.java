package com.g1.msfacturationamo.payment;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Audit trace of an applied payment order for an FSE (Flyway V11).
 * {@code payment_reference} is globally unique so duplicate payment orders have no second effect.
 */
@Entity
@Table(name = "payment_trace")
public class PaymentTrace {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false)
    private Long id;

    @Column(name = "fse_id", nullable = false, length = 64)
    private String fseId;

    @Column(name = "payment_reference", nullable = false, unique = true, length = 128)
    private String paymentReference;

    @Column(name = "status", nullable = false, length = 24)
    private String status;

    @Column(name = "montant", precision = 12, scale = 2)
    private BigDecimal montant;

    @Column(name = "motif")
    private String motif;

    @Column(name = "event_id", nullable = false)
    private UUID eventId;

    @JdbcTypeCode(SqlTypes.TIMESTAMP_WITH_TIMEZONE)
    @Column(name = "processed_at", nullable = false)
    private Instant processedAt;

    public PaymentTrace() {
        // JPA
    }

    public Long getId() {
        return id;
    }

    public String getFseId() {
        return fseId;
    }

    public String getPaymentReference() {
        return paymentReference;
    }

    public String getStatus() {
        return status;
    }

    public BigDecimal getMontant() {
        return montant;
    }

    public String getMotif() {
        return motif;
    }

    public UUID getEventId() {
        return eventId;
    }

    public Instant getProcessedAt() {
        return processedAt;
    }
}
