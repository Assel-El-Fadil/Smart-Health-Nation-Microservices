package com.g1.msfacturationamo.outbox;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

/**
 * Repository for {@link OutboxEvent}.
 * The relay uses a native PostgreSQL query with {@code FOR UPDATE SKIP LOCKED}
 * so that multiple relay instances (or relay + test) never double-publish.
 */
public interface OutboxEventRepository extends JpaRepository<OutboxEvent, UUID> {

    /**
     * Atomically claim a batch of unpublished events, ordered by {@code created_at}.
     * Rows already locked by another transaction are skipped.
     *
     * @param batchSize maximum number of rows to claim in one poll cycle
     */
    @Query(value = """
            SELECT *
            FROM outbox_event
            WHERE published_at IS NULL
            ORDER BY created_at
            LIMIT :batchSize
            FOR UPDATE SKIP LOCKED
            """,
            nativeQuery = true)
    List<OutboxEvent> claimUnpublished(@Param("batchSize") int batchSize);
}
