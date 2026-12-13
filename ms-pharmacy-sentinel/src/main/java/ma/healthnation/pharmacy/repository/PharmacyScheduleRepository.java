package ma.healthnation.pharmacy.repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import ma.healthnation.pharmacy.entity.DutyStatus;
import ma.healthnation.pharmacy.entity.DutyType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class PharmacyScheduleRepository {
    private final JdbcTemplate db;

    public PharmacyScheduleRepository(JdbcTemplate db) {
        this.db = db;
    }

    public List<OpeningSlot> openingHours(String pharmacyCode) {
        return db.query("""
                SELECT id, pharmacy_code, day_of_week, opens_at, closes_at, active, updated_by, updated_at
                FROM pharmacy_opening_hours
                WHERE pharmacy_code = ? AND active
                ORDER BY day_of_week, opens_at, id
                """, (row, index) -> new OpeningSlot(
                row.getLong("id"), row.getString("pharmacy_code"), row.getInt("day_of_week"),
                row.getTime("opens_at").toLocalTime(), row.getTime("closes_at").toLocalTime(),
                row.getBoolean("active"), row.getString("updated_by"),
                row.getObject("updated_at", OffsetDateTime.class)), pharmacyCode);
    }

    public void replaceOpeningHours(String pharmacyCode, List<OpeningSlotInput> slots, String actorUid,
                                    String auditDetails) {
        db.update("DELETE FROM pharmacy_opening_hours WHERE pharmacy_code = ?", pharmacyCode);
        for (OpeningSlotInput slot : slots) {
            db.update("""
                    INSERT INTO pharmacy_opening_hours
                        (pharmacy_code, day_of_week, opens_at, closes_at, active, updated_by, updated_at)
                    VALUES (?, ?, ?, ?, TRUE, ?, CURRENT_TIMESTAMP)
                    """, pharmacyCode, slot.dayOfWeek(), slot.opensAt(), slot.closesAt(), actorUid);
        }
        audit(pharmacyCode, actorUid, "OPENING_HOURS", null, "REPLACED", auditDetails);
    }

    public UUID insertDuty(String pharmacyCode, Instant startsAt, Instant endsAt, DutyType dutyType,
                           String proposedByUid, String note) {
        UUID id = UUID.randomUUID();
        db.update("""
                INSERT INTO pharmacy_duty_roster
                    (id, pharmacy_code, starts_at, ends_at, duty_type, status, proposed_by_uid, review_note)
                VALUES (?, ?, ?, ?, ?, 'PENDING', ?, ?)
                """, id, pharmacyCode, utc(startsAt), utc(endsAt), dutyType.name(), proposedByUid, note);
        audit(pharmacyCode, proposedByUid, "DUTY", id.toString(), "PROPOSED",
                "{\"duty_type\":\"" + dutyType.name() + "\"}");
        return id;
    }

    public List<Duty> duties(String pharmacyCode, DutyStatus status) {
        StringBuilder sql = new StringBuilder("""
                SELECT id, pharmacy_code, starts_at, ends_at, duty_type, status, proposed_by_uid,
                       reviewed_by_uid, reviewed_at, review_note, created_at, updated_at
                FROM pharmacy_duty_roster WHERE pharmacy_code = ?
                """);
        List<Object> args = new ArrayList<>();
        args.add(pharmacyCode);
        if (status != null) {
            sql.append(" AND status = ?");
            args.add(status.name());
        }
        sql.append(" ORDER BY starts_at DESC, id DESC");
        return db.query(sql.toString(), PharmacyScheduleRepository::mapDuty, args.toArray());
    }

    public List<Duty> reviewQueue(DutyStatus status) {
        return db.query("""
                SELECT id, pharmacy_code, starts_at, ends_at, duty_type, status, proposed_by_uid,
                       reviewed_by_uid, reviewed_at, review_note, created_at, updated_at
                FROM pharmacy_duty_roster
                WHERE status = ?
                ORDER BY starts_at, pharmacy_code, id
                """, PharmacyScheduleRepository::mapDuty, status.name());
    }

    public List<Duty> publishedDuties(String pharmacyCode) {
        return db.query("""
                SELECT id, pharmacy_code, starts_at, ends_at, duty_type, status, proposed_by_uid,
                       reviewed_by_uid, reviewed_at, review_note, created_at, updated_at
                FROM pharmacy_duty_roster
                WHERE pharmacy_code = ? AND status = 'PUBLISHED'
                ORDER BY starts_at, id
                """, PharmacyScheduleRepository::mapDuty, pharmacyCode);
    }

    public Optional<Duty> findDuty(UUID id) {
        return db.query("""
                SELECT id, pharmacy_code, starts_at, ends_at, duty_type, status, proposed_by_uid,
                       reviewed_by_uid, reviewed_at, review_note, created_at, updated_at
                FROM pharmacy_duty_roster WHERE id = ?
                """, PharmacyScheduleRepository::mapDuty, id).stream().findFirst();
    }

    public boolean cancelPendingDuty(UUID id, String pharmacyCode, String actorUid) {
        boolean changed = db.update("""
                UPDATE pharmacy_duty_roster
                SET status = 'CANCELLED', reviewed_by_uid = ?, reviewed_at = CURRENT_TIMESTAMP,
                    updated_at = CURRENT_TIMESTAMP
                WHERE id = ? AND pharmacy_code = ? AND proposed_by_uid = ? AND status = 'PENDING'
                """, actorUid, id, pharmacyCode, actorUid) == 1;
        if (changed) audit(pharmacyCode, actorUid, "DUTY", id.toString(), "CANCELLED", "{}");
        return changed;
    }

    public Optional<Duty> reviewDuty(UUID id, DutyStatus target, String actorUid, String note) {
        var result = db.query("""
                UPDATE pharmacy_duty_roster
                SET status = ?, reviewed_by_uid = ?, reviewed_at = CURRENT_TIMESTAMP,
                    review_note = ?, updated_at = CURRENT_TIMESTAMP
                WHERE id = ? AND status = 'PENDING'
                RETURNING id, pharmacy_code, starts_at, ends_at, duty_type, status, proposed_by_uid,
                          reviewed_by_uid, reviewed_at, review_note, created_at, updated_at
                """, PharmacyScheduleRepository::mapDuty, target.name(), actorUid, note, id);
        if (result.isEmpty()) return Optional.empty();
        Duty duty = result.getFirst();
        audit(duty.pharmacyCode(), actorUid, "DUTY", id.toString(), target.name(), "{}");
        return Optional.of(duty);
    }

    public boolean hasPublishedDuty(String pharmacyCode) {
        return Boolean.TRUE.equals(db.queryForObject("""
                SELECT EXISTS (SELECT 1 FROM pharmacy_duty_roster
                               WHERE pharmacy_code = ? AND status = 'PUBLISHED')
                """, Boolean.class, pharmacyCode));
    }

    public boolean hasOpeningHours(String pharmacyCode) {
        return Boolean.TRUE.equals(db.queryForObject("""
                SELECT EXISTS (SELECT 1 FROM pharmacy_opening_hours
                               WHERE pharmacy_code = ? AND active)
                """, Boolean.class, pharmacyCode));
    }

    private void audit(String pharmacyCode, String actorUid, String entityType, String entityId,
                       String operation, String details) {
        db.update("""
                INSERT INTO pharmacy_schedule_audit
                    (pharmacy_code, actor_uid, entity_type, entity_id, operation, details)
                VALUES (?, ?, ?, ?, ?, ?::jsonb)
                """, pharmacyCode, actorUid, entityType, entityId, operation,
                details == null || details.isBlank() ? "{}" : details);
    }

    private static OffsetDateTime utc(Instant value) {
        return OffsetDateTime.ofInstant(value, ZoneOffset.UTC);
    }

    private static Duty mapDuty(ResultSet row, int index) throws SQLException {
        OffsetDateTime reviewedAt = row.getObject("reviewed_at", OffsetDateTime.class);
        return new Duty(row.getObject("id", UUID.class), row.getString("pharmacy_code"),
                row.getObject("starts_at", OffsetDateTime.class).toInstant(),
                row.getObject("ends_at", OffsetDateTime.class).toInstant(),
                DutyType.valueOf(row.getString("duty_type")), DutyStatus.valueOf(row.getString("status")),
                row.getString("proposed_by_uid"), row.getString("reviewed_by_uid"),
                reviewedAt == null ? null : reviewedAt.toInstant(), row.getString("review_note"),
                row.getObject("created_at", OffsetDateTime.class), row.getObject("updated_at", OffsetDateTime.class));
    }

    public record OpeningSlot(long id, String pharmacyCode, int dayOfWeek, LocalTime opensAt,
                              LocalTime closesAt, boolean active, String updatedBy, OffsetDateTime updatedAt) {}

    public record OpeningSlotInput(int dayOfWeek, LocalTime opensAt, LocalTime closesAt) {}

    public record Duty(UUID id, String pharmacyCode, Instant startsAt, Instant endsAt, DutyType dutyType,
                       DutyStatus status, String proposedByUid, String reviewedByUid, Instant reviewedAt,
                       String reviewNote, OffsetDateTime createdAt, OffsetDateTime updatedAt) {}
}
