package com.g1.msfacturationamo.stats;

import com.g1.msfacturationamo.stats.StatsResponse.Category;
import com.g1.msfacturationamo.stats.StatsResponse.Element;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class AmoStatsService {

    private static final List<String> FSE_STATUSES = List.of("RECUE", "VALIDEE", "REJETEE", "PAID", "REJECTED");
    private static final List<String> PAYMENT_STATUSES = List.of("PAID", "REJECTED");

    private final JdbcTemplate jdbc;

    public AmoStatsService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public StatsResponse generate(Instant now) {
        LocalDate end = LocalDate.ofInstant(now, ZoneOffset.UTC);
        LocalDate start = end.minusDays(7);
        OffsetDateTime startUtc = start.atStartOfDay().atOffset(ZoneOffset.UTC);
        OffsetDateTime endUtc = end.atStartOfDay().atOffset(ZoneOffset.UTC);
        Map<String, String> period = Map.of("debut_inclus", startUtc.toInstant().toString(),
                "fin_exclue", endUtc.toInstant().toString());

        Map<String, Long> counts = jdbc.query("""
                SELECT statut_fse, COUNT(*) AS total
                FROM (
                    SELECT statut_fse FROM fse_consultation WHERE mode = 'REAL'
                    UNION ALL
                    SELECT statut_fse FROM fse_pharmacy WHERE mode = 'REAL'
                ) fse
                GROUP BY statut_fse
                """, rs -> {
                    Map<String, Long> result = new HashMap<>();
                    while (rs.next()) {
                        result.put(rs.getString("statut_fse"), rs.getLong("total"));
                    }
                    return result;
                });

        List<DailyFse> daily = jdbc.query("""
                SELECT CAST(created_at AT TIME ZONE 'UTC' AS date) AS jour, type_fse,
                       COUNT(*) AS total, SUM(montant_facture) AS facture,
                       COALESCE(SUM(part_amo_remboursee), 0) AS part_amo,
                       COUNT(part_amo_remboursee) AS effectif_amo
                FROM (
                    SELECT created_at, montant_facture, part_amo_remboursee, 'consultation' AS type_fse
                    FROM fse_consultation WHERE mode = 'REAL' AND created_at >= ? AND created_at < ?
                    UNION ALL
                    SELECT created_at, montant_facture, part_amo_remboursee, 'pharmacie' AS type_fse
                    FROM fse_pharmacy WHERE mode = 'REAL' AND created_at >= ? AND created_at < ?
                ) fse
                GROUP BY jour, type_fse
                """, (rs, row) -> new DailyFse(rs.getObject("jour", LocalDate.class), rs.getString("type_fse"),
                        rs.getLong("total"), rs.getBigDecimal("facture"), rs.getBigDecimal("part_amo"),
                        rs.getLong("effectif_amo")), startUtc, endUtc, startUtc, endUtc);
        Map<LocalDate, Map<String, Long>> dailyCounts = new HashMap<>();
        BigDecimal billed = BigDecimal.ZERO;
        BigDecimal amo = BigDecimal.ZERO;
        long amoCount = 0;
        for (DailyFse day : daily) {
            dailyCounts.computeIfAbsent(day.day(), ignored -> new HashMap<>()).put(day.type(), day.count());
            billed = billed.add(day.billed());
            amo = amo.add(day.amo());
            amoCount += day.amoCount();
        }
        List<Map<String, Object>> points = start.datesUntil(end).map(day -> {
            Map<String, Long> totals = dailyCounts.getOrDefault(day, Map.of());
            return Map.<String, Object>of("jour", day.toString(),
                    "consultation", totals.getOrDefault("consultation", 0L),
                    "pharmacie", totals.getOrDefault("pharmacie", 0L));
        }).toList();

        // Le consommateur de paiements résout une référence pharmacie avant une consultation.
        Map<String, Payment> payments = jdbc.query("""
                SELECT p.status, COUNT(*) AS total,
                       AVG(EXTRACT(EPOCH FROM (p.processed_at - COALESCE(ph.created_at, c.created_at))) / 3600)
                           AS delai_heures
                FROM payment_trace p
                LEFT JOIN fse_pharmacy ph ON ph.fse_id = p.fse_id
                LEFT JOIN fse_consultation c ON c.fse_id = p.fse_id AND ph.fse_id IS NULL
                WHERE p.processed_at >= ? AND p.processed_at < ?
                  AND COALESCE(ph.mode, c.mode) = 'REAL' AND p.status IN ('PAID', 'REJECTED')
                GROUP BY p.status
                """, rs -> {
                    Map<String, Payment> result = new HashMap<>();
                    while (rs.next()) {
                        result.put(rs.getString("status"), new Payment(rs.getLong("total"),
                                rs.getBigDecimal("delai_heures")));
                    }
                    return result;
                }, startUtc, endUtc);
        Payment paid = payments.getOrDefault("PAID", Payment.EMPTY);
        Map<String, Object> delay = new HashMap<>();
        delay.put("valeur", paid.averageHours());
        delay.put("unite", "heures");
        delay.put("effectif", paid.count());
        delay.put("periode", period);

        Long backlog = jdbc.queryForObject("""
                SELECT COUNT(*) FROM outbox_event WHERE event_type = 'fse.validee' AND published_at IS NULL
                """, Long.class);

        return new StatsResponse("amo", now.toString(), List.of(
                new Element("fse_par_statut", "FSE par statut courant", "barres", Map.of("categories",
                        FSE_STATUSES.stream().map(status -> new Category(status, counts.getOrDefault(status, 0L))).toList())),
                new Element("fse_enregistrees_par_jour", "FSE enregistrées par jour", "courbe",
                        Map.of("periode", period, "points", points)),
                new Element("montant_facture", "Montant facturé enregistré", "kpi",
                        Map.of("valeur", billed, "unite", "MAD", "periode", period)),
                new Element("part_amo_calculee", "Part AMO calculée", "kpi",
                        Map.of("valeur", amo, "unite", "MAD", "effectif", amoCount, "periode", period)),
                new Element("traitements_paiement_par_statut", "Traitements de paiement par statut", "barres",
                        Map.of("periode", period, "categories", PAYMENT_STATUSES.stream()
                                .map(status -> new Category(status, payments.getOrDefault(status, Payment.EMPTY).count())).toList())),
                new Element("delai_moyen_traitement_paiement", "Délai moyen jusqu’au traitement du paiement", "kpi", delay),
                new Element("evenements_fse_a_publier", "Événements FSE à publier", "kpi",
                        Map.of("valeur", backlog, "unite", "evenements"))));
    }

    private record DailyFse(LocalDate day, String type, long count, BigDecimal billed, BigDecimal amo, long amoCount) {
    }

    private record Payment(long count, BigDecimal averageHours) {
        private static final Payment EMPTY = new Payment(0, null);
    }
}
