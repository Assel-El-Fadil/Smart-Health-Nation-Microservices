package ma.healthnation.pharmacy.repository;

import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class DispensationOutboxRepository {
    private final JdbcTemplate db;

    public DispensationOutboxRepository(JdbcTemplate db) {
        this.db = db;
    }

    public void add(UUID id, String prescription, String payload) {
        db.update("insert into dispensation_outbox (dispensation_id, prescription_ref, payload) values (?, ?, ?)",
                id, prescription, payload);
    }

    public Optional<String> status(UUID id) {
        return db.query("""
                select case when published_at is null then 'EN_ATTENTE' else 'PUBLIEE' end
                from dispensation_outbox where dispensation_id = ?
                """, (rs, row) -> rs.getString(1), id).stream().findFirst();
    }

    public Optional<Event> lockNext() {
        return db.query("""
                select event.dispensation_id, event.prescription_ref, event.payload
                from dispensation_outbox event
                where event.published_at is null and event.next_attempt_at <= current_timestamp
                  and not exists (
                      select 1 from dispensation_outbox earlier
                      where earlier.prescription_ref = event.prescription_ref and earlier.published_at is null
                        and (earlier.created_at, earlier.dispensation_id) < (event.created_at, event.dispensation_id)
                  )
                order by event.next_attempt_at, event.created_at limit 1 for update of event skip locked
                """, (rs, row) -> new Event(rs.getObject(1, UUID.class), rs.getString(2), rs.getString(3)))
                .stream().findFirst();
    }

    public void markPublished(UUID id) {
        db.update("""
                update dispensation_outbox set published_at = current_timestamp where dispensation_id = ?
                """, id);
    }

    public void defer(UUID id) {
        db.update("""
                update dispensation_outbox set next_attempt_at = current_timestamp + interval '15 seconds'
                where dispensation_id = ?
                """, id);
    }

    public record Event(UUID id, String prescriptionRef, String payload) {}
}
