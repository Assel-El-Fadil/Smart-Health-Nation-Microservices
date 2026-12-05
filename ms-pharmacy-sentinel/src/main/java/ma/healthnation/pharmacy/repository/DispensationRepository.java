package ma.healthnation.pharmacy.repository;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import ma.healthnation.pharmacy.entity.DispensationTransaction;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class DispensationRepository {
    private final JdbcTemplate db;

    public DispensationRepository(JdbcTemplate db) {
        this.db = db;
    }

    public void create(UUID id, String uid, String office, String hash) {
        db.update("""
                insert into dispensation_transaction (id, actor_uid, office_code, request_hash, expected_lines)
                values (?, ?, ?, ?, ?) on conflict (id) do nothing
                """, id, uid, office, hash, 1);
    }

    public Optional<DispensationTransaction> find(UUID id, String uid, String office, boolean lock) {
        String sql = """
                select request_hash, confirmed_at, dpi_status, expected_lines
                from dispensation_transaction where id = ? and actor_uid = ? and office_code = ?
                """;
        return db.query(lock ? sql + " for update" : sql,
                (rs, row) -> new DispensationTransaction(rs.getString(1),
                        rs.getObject(2, OffsetDateTime.class).toInstant(), rs.getString(3), rs.getInt(4)),
                id, uid, office).stream().findFirst();
    }

    public void updateDpiStatus(UUID id, String status) {
        db.update("update dispensation_transaction set dpi_status = ? where id = ?", status, id);
    }

    public void markOutsideAmo(UUID id) {
        db.update("""
                insert into dispensation_billing_line (transaction_id, line_number, status)
                values (?, 1, 'HORS_AMO') on conflict (transaction_id, line_number) do nothing
                """, id);
    }

    public List<String> billingStatuses(UUID id) {
        return db.queryForList("""
                select status from dispensation_billing_line where transaction_id = ?
                """, String.class, id);
    }

    public List<String> billingStatus(UUID id, int index) {
        return db.queryForList("""
                select status from dispensation_billing_line where transaction_id = ? and line_number = ?
                """, String.class, id, index);
    }

    public void saveBillingStatus(UUID id, int index, String status) {
        db.update("""
                insert into dispensation_billing_line (transaction_id, line_number, status)
                values (?, ?, ?) on conflict (transaction_id, line_number) do update set status = excluded.status
                """, id, index, status);
    }
}
