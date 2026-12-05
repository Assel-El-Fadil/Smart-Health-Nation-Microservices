package com.g1.msfacturationamo.payment;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Repository for {@link PaymentTrace}. */
public interface PaymentTraceRepository extends JpaRepository<PaymentTrace, Long> {

    boolean existsByPaymentReference(String paymentReference);

    /**
     * Inserts a payment trace atomically if {@code payment_reference} is not already present.
     * Returns 1 when inserted, 0 on duplicate {@code payment_reference}.
     */
    @Modifying
    @Query(value = """
            INSERT INTO payment_trace (fse_id, payment_reference, status, montant, motif, event_id, processed_at)
            VALUES (:fseId, :paymentReference, :status, :montant, :motif, :eventId, :processedAt)
            ON CONFLICT (payment_reference) DO NOTHING
            """,
            nativeQuery = true)
    int insertIgnore(
            @Param("fseId") String fseId,
            @Param("paymentReference") String paymentReference,
            @Param("status") String status,
            @Param("montant") BigDecimal montant,
            @Param("motif") String motif,
            @Param("eventId") UUID eventId,
            @Param("processedAt") Instant processedAt);
}
