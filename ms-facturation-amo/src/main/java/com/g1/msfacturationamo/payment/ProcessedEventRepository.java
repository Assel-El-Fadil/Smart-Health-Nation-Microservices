package com.g1.msfacturationamo.payment;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.UUID;

/** Repository for idempotent event deduplication ({@code processed_event}). */
public interface ProcessedEventRepository extends JpaRepository<ProcessedEvent, UUID> {

    /**
     * Inserts the event ID atomically if absent. Returns 1 when inserted, 0 when already present,
     * without aborting the surrounding PostgreSQL transaction on duplicates.
     */
    @Modifying
    @Query(value = """
            INSERT INTO processed_event (event_id, event_type, processed_at)
            VALUES (:eventId, :eventType, :processedAt)
            ON CONFLICT (event_id) DO NOTHING
            """,
            nativeQuery = true)
    int insertIgnore(
            @Param("eventId") UUID eventId,
            @Param("eventType") String eventType,
            @Param("processedAt") Instant processedAt);
}
