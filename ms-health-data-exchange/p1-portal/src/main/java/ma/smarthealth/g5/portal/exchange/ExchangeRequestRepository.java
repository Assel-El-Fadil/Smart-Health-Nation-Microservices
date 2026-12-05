package ma.smarthealth.g5.portal.exchange;

import java.sql.PreparedStatement;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.stereotype.Repository;

@Repository
public class ExchangeRequestRepository {
    private static final RowMapper<ExchangeRequest> REQUEST_MAPPER = (rs, rowNum) -> new ExchangeRequest(
            rs.getLong("id"),
            rs.getString("request_reference"),
            rs.getString("patient_ins"),
            rs.getString("patient_reference"),
            rs.getString("encounter_id"),
            rs.getString("requesting_user_id"),
            rs.getString("requesting_doctor_inpe"),
            rs.getString("source_hospital_id"),
            rs.getString("target_hospital_id"),
            rs.getString("document_category"),
            rs.getString("document_reference"),
            rs.getString("reason"),
            ExchangeRequestStatus.valueOf(rs.getString("status")),
            toInstant(rs.getTimestamp("created_at")),
            toInstant(rs.getTimestamp("updated_at")));

    private final JdbcTemplate jdbc;

    public ExchangeRequestRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public ExchangeRequest insert(
            CreateExchangeRequestRequest body, String userId, String doctorInpe,
            String targetHospitalId, Duration expiry) {
        String reference = UUID.randomUUID().toString();
        KeyHolder keyHolder = new GeneratedKeyHolder();
        Timestamp expiresAt = toTimestamp(Instant.now().plus(expiry));
        jdbc.update(connection -> {
            PreparedStatement statement = connection.prepareStatement("""
                    INSERT INTO exchange_requests
                    (request_reference, patient_ins, patient_reference, encounter_id,
                     requesting_user_id, requesting_doctor_inpe, source_hospital_id, target_hospital_id,
                     document_category, reason, status, expires_at)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """, new String[]{"id"});
            statement.setString(1, reference);
            statement.setString(2, body.patientIns());
            statement.setString(3, body.patientReference());
            statement.setString(4, body.encounterId());
            statement.setString(5, userId);
            statement.setString(6, doctorInpe);
            statement.setString(7, body.sourceHospitalId());
            statement.setString(8, targetHospitalId);
            statement.setString(9, body.documentCategory());
            statement.setString(10, body.reason().trim());
            statement.setString(11, ExchangeRequestStatus.PENDING.name());
            statement.setTimestamp(12, expiresAt);
            return statement;
        }, keyHolder);
        Number key = keyHolder.getKey();
        if (key == null) {
            throw new IllegalStateException("Database did not return the new exchange request id");
        }
        return findByReference(reference).orElseThrow(
                () -> new IllegalStateException("Created exchange request could not be reloaded"));
    }

    public Optional<ExchangeRequest> findByReference(String reference) {
        return jdbc.query("SELECT * FROM exchange_requests WHERE request_reference = ?",
                        REQUEST_MAPPER, reference)
                .stream().findFirst();
    }

    public List<ExchangeRequest> findVisible(
            String userId,
            String doctorInpe,
            String targetHospitalId,
            ExchangeRequestStatus status,
            String patientIns,
            String sourceHospitalId,
            Instant createdFrom,
            Instant createdTo) {
        StringBuilder sql = new StringBuilder("""
                SELECT * FROM exchange_requests
                WHERE (requesting_user_id = ?
                    OR (requesting_user_id = ? AND requesting_doctor_inpe = ?))
                  AND target_hospital_id = ?
                """);
        List<Object> args = new ArrayList<>(List.of(userId, doctorInpe, doctorInpe, targetHospitalId));
        if (status != null) {
            sql.append(" AND status = ?");
            args.add(status.name());
        }
        if (patientIns != null) {
            sql.append(" AND patient_ins = ?");
            args.add(patientIns);
        }
        if (sourceHospitalId != null) {
            sql.append(" AND source_hospital_id = ?");
            args.add(sourceHospitalId);
        }
        if (createdFrom != null) {
            sql.append(" AND created_at >= ?");
            args.add(toTimestamp(createdFrom));
        }
        if (createdTo != null) {
            sql.append(" AND created_at <= ?");
            args.add(toTimestamp(createdTo));
        }
        sql.append(" ORDER BY created_at DESC, id DESC");
        return jdbc.query(sql.toString(), REQUEST_MAPPER, args.toArray());
    }

    public boolean hasDuplicateActiveRequest(CreateExchangeRequestRequest body, String userId, String doctorInpe,
                                             String targetHospitalId) {
        Integer count = jdbc.queryForObject("""
                SELECT COUNT(*) FROM exchange_requests
                WHERE patient_ins = ? AND ((encounter_id IS NULL AND ? IS NULL) OR encounter_id = ?)
                  AND (requesting_user_id = ?
                    OR (requesting_user_id = ? AND requesting_doctor_inpe = ?))
                  AND target_hospital_id = ? AND source_hospital_id = ? AND document_category = ?
                  AND status IN ('PENDING', 'AWAITING_AUTHORIZATION', 'AUTHORIZED')
                """, Integer.class,
                body.patientIns(), body.encounterId(), body.encounterId(),
                userId, doctorInpe, doctorInpe, targetHospitalId,
                body.sourceHospitalId(), body.documentCategory());
        return count != null && count > 0;
    }

    public void addEvent(long requestId, String eventType, String actorId, String details) {
        jdbc.update("""
                INSERT INTO exchange_request_events (request_id, event_type, actor_id, details)
                VALUES (?, ?, ?, ?)
                """, requestId, eventType, actorId, details);
    }

    public List<ExchangeRequestEvent> findEvents(long requestId) {
        return jdbc.query("""
                SELECT event_type, actor_id, details, created_at
                FROM exchange_request_events WHERE request_id = ?
                ORDER BY created_at ASC, id ASC
                """, (rs, rowNum) -> new ExchangeRequestEvent(
                rs.getString("event_type"),
                rs.getString("actor_id"),
                rs.getString("details"),
                toInstant(rs.getTimestamp("created_at"))), requestId);
    }

    public boolean transition(
            ExchangeRequest request, ExchangeRequestStatus nextStatus, String documentReference) {
        return jdbc.update("""
                UPDATE exchange_requests
                SET status = ?, document_reference = COALESCE(?, document_reference),
                    updated_at = CURRENT_TIMESTAMP(3)
                WHERE id = ? AND status = ?
                """, nextStatus.name(), documentReference, request.id(), request.status().name()) == 1;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean recordG4AccessRejection(long requestId, String actorId, String details) {
        int updated = jdbc.update("""
                UPDATE exchange_requests
                SET status = 'REJECTED', updated_at = CURRENT_TIMESTAMP(3)
                WHERE id = ? AND status = 'AWAITING_AUTHORIZATION'
                """, requestId);
        if (updated == 1) {
            addEvent(requestId, "G4_ACCESS_REJECTED", actorId, details);
        }
        return updated == 1;
    }

    public void expireAwaitingRequests(Instant now) {
        List<Long> expired = jdbc.query("""
                SELECT id FROM exchange_requests
                WHERE status IN ('PENDING', 'AWAITING_AUTHORIZATION') AND expires_at <= ?
                """, (rs, rowNum) -> rs.getLong(1), toTimestamp(now));
        for (Long id : expired) {
            int updated = jdbc.update("""
                    UPDATE exchange_requests
                    SET status = 'EXPIRED', updated_at = CURRENT_TIMESTAMP(3)
                    WHERE id = ? AND status IN ('PENDING', 'AWAITING_AUTHORIZATION')
                      AND expires_at <= ?
                    """, id, toTimestamp(now));
            if (updated == 1) {
                addEvent(id, "REQUEST_EXPIRED", "system",
                        "Délai d'attente de l'autorisation dépassé");
            }
        }
    }

    public Optional<String> findDocumentReference(long requestId) {
        return jdbc.query("""
                SELECT document_reference FROM exchange_requests WHERE id = ? AND document_reference IS NOT NULL
                """, (rs, rowNum) -> rs.getString(1), requestId).stream().findFirst();
    }

    public boolean recordDocumentReference(long requestId, String documentReference) {
        return jdbc.update("""
                UPDATE exchange_requests
                SET document_reference = ?, updated_at = CURRENT_TIMESTAMP(3)
                WHERE id = ? AND document_reference IS NULL
                """, documentReference, requestId) == 1;
    }

    private static Instant toInstant(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toInstant();
    }

    private static Timestamp toTimestamp(Instant instant) {
        return Timestamp.from(instant);
    }
}
