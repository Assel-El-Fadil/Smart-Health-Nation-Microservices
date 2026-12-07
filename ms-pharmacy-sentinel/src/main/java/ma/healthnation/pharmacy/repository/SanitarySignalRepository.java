package ma.healthnation.pharmacy.repository;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Sanitary signals (table sanitary_signal) and the aggregates the detection rules read. */
@Repository
public class SanitarySignalRepository {
    private static final String COLUMNS = """
            id, signal_type, region_code, subject, period_start, period_end, observed_value, expected_value,
            score, status, detected_at, reviewed_by_uid, reviewed_at, review_note
            """;

    private final JdbcTemplate jdbc;

    public SanitarySignalRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Accepted sales per region, therapeutic class and day, between two dates (inclusive). */
    public List<DailySales> dailySalesByRegionAndClass(LocalDate from, LocalDate to) {
        return jdbc.query("""
                select o.region_code, m.product_class, b.sales_date, sum(l.quantity) as quantity
                from sales_line l
                join sales_ingestion_batch b on b.id = l.batch_id
                join pharmacy_office o on o.code = b.pharmacy_code
                join medication_catalog m on m.id = l.medication_id
                where b.status = 'ACCEPTED' and b.sales_date between ? and ?
                group by o.region_code, m.product_class, b.sales_date
                """, (rs, row) -> new DailySales(rs.getString(1), rs.getString(2),
                rs.getObject(3, LocalDate.class), rs.getLong(4)), from, to);
    }

    /** Medications with active shortage reports from at least {@code minOffices} offices of one region. */
    public List<ShortageCluster> shortageClusters(Instant since, int minOffices) {
        return jdbc.query("""
                select o.region_code, s.medication_system, s.medication_code, count(distinct s.pharmacy_code)
                from shortage_report s
                join pharmacy_office o on o.code = s.pharmacy_code
                where s.status = 'REPORTED' and s.reported_at >= ?
                group by o.region_code, s.medication_system, s.medication_code
                having count(distinct s.pharmacy_code) >= ?
                """, (rs, row) -> new ShortageCluster(rs.getString(1), rs.getString(2), rs.getString(3),
                rs.getLong(4)), utc(since), minOffices);
    }

    /** Active sentinel offices per region and how many of them sent an accepted batch for {@code day}. */
    public List<RegionParticipation> participationByRegion(LocalDate day) {
        return jdbc.query("""
                select o.region_code, count(*) as expected,
                       count(*) filter (where exists (
                           select 1 from sales_ingestion_batch b
                           where b.pharmacy_code = e.pharmacy_code and b.sales_date = ? and b.status = 'ACCEPTED'))
                       as reporting
                from sentinel_enrollment e
                join pharmacy_office o on o.code = e.pharmacy_code
                where e.ended_at is null and o.active
                group by o.region_code
                """, (rs, row) -> new RegionParticipation(rs.getString(1), rs.getLong(2), rs.getLong(3)), day);
    }

    /**
     * Stores a signal unless the same type, region and subject already has one whose period overlaps:
     * re-running the detection (nightly or by hand) never duplicates a signal.
     */
    public boolean insertIfNew(Signal signal) {
        return jdbc.update("""
                insert into sanitary_signal (id, signal_type, region_code, subject, period_start, period_end,
                    observed_value, expected_value, score, status, detected_at)
                select ?, ?, ?, ?, ?, ?, ?, ?, ?, 'NEW', ?
                where not exists (
                    select 1 from sanitary_signal
                    where signal_type = ? and region_code = ? and subject = ? and period_end >= ? and period_start <= ?)
                on conflict do nothing
                """, signal.id(), signal.type(), signal.regionCode(), signal.subject(), signal.periodStart(),
                signal.periodEnd(), signal.observed(), signal.expected(), signal.score(), utc(signal.detectedAt()),
                signal.type(), signal.regionCode(), signal.subject(), signal.periodStart(), signal.periodEnd()) == 1;
    }

    public List<Signal> find(String status, String regionCode, int limit) {
        var sql = new StringBuilder("select " + COLUMNS + " from sanitary_signal where true");
        var args = new ArrayList<Object>();
        if (status != null && !status.isBlank()) {
            sql.append(" and status = ?");
            args.add(status.strip().toUpperCase());
        }
        if (regionCode != null && !regionCode.isBlank()) {
            sql.append(" and region_code = ?");
            args.add(regionCode.strip().toUpperCase());
        }
        sql.append(" order by detected_at desc, score desc limit ?");
        args.add(limit);
        return jdbc.query(sql.toString(), (rs, row) -> map(rs), args.toArray());
    }

    public Optional<Signal> findById(UUID id) {
        return jdbc.query("select " + COLUMNS + " from sanitary_signal where id = ?", (rs, row) -> map(rs), id)
                .stream().findFirst();
    }

    /** Moves a NEW signal to its review outcome; false when it was already reviewed. */
    public boolean review(UUID id, String status, String reviewerUid, String note, Instant at) {
        return jdbc.update("""
                update sanitary_signal set status = ?, reviewed_by_uid = ?, reviewed_at = ?, review_note = ?
                where id = ? and status = 'NEW'
                """, status, reviewerUid, utc(at), note, id) == 1;
    }

    private static Signal map(ResultSet rs) throws SQLException {
        var reviewedAt = rs.getObject("reviewed_at", OffsetDateTime.class);
        return new Signal(rs.getObject("id", UUID.class), rs.getString("signal_type"), rs.getString("region_code"),
                rs.getString("subject"), rs.getObject("period_start", LocalDate.class),
                rs.getObject("period_end", LocalDate.class), rs.getBigDecimal("observed_value"),
                rs.getBigDecimal("expected_value"), rs.getBigDecimal("score"), rs.getString("status"),
                rs.getObject("detected_at", OffsetDateTime.class).toInstant(), rs.getString("reviewed_by_uid"),
                reviewedAt == null ? null : reviewedAt.toInstant(), rs.getString("review_note"));
    }

    private static OffsetDateTime utc(Instant instant) {
        return OffsetDateTime.ofInstant(instant, ZoneOffset.UTC);
    }

    public record DailySales(String regionCode, String productClass, LocalDate day, long quantity) {}

    public record ShortageCluster(String regionCode, String medicationSystem, String medicationCode, long offices) {}

    public record RegionParticipation(String regionCode, long expected, long reporting) {}

    public record Signal(UUID id, String type, String regionCode, String subject, LocalDate periodStart,
                         LocalDate periodEnd, BigDecimal observed, BigDecimal expected, BigDecimal score,
                         String status, Instant detectedAt, String reviewedByUid, Instant reviewedAt,
                         String reviewNote) {}
}
