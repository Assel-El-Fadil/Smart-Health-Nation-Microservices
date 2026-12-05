package com.g1.msidentiteins.stats;

import com.g1.msidentiteins.entity.IdentityStatus;
import com.g1.msidentiteins.entity.MergeAction;
import com.g1.msidentiteins.stats.StatsResponse.Category;
import com.g1.msidentiteins.stats.StatsResponse.Element;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class IdentityStatsService {

    private final JdbcTemplate jdbc;

    public IdentityStatsService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public StatsResponse generate(Instant now) {
        LocalDate end = LocalDate.ofInstant(now, ZoneOffset.UTC);
        LocalDate start = end.minusDays(7);
        Map<String, String> period = Map.of(
                "debut_inclus", start.atStartOfDay().toInstant(ZoneOffset.UTC).toString(),
                "fin_exclue", end.atStartOfDay().toInstant(ZoneOffset.UTC).toString());

        Map<String, Long> patients = jdbc.query("SELECT statut, COUNT(*) AS total FROM patient GROUP BY statut", rs -> {
            Map<String, Long> counts = new HashMap<>();
            while (rs.next()) {
                counts.put(rs.getString("statut"), rs.getLong("total"));
            }
            return counts;
        });
        long active = patients.getOrDefault(IdentityStatus.PROVISOIRE.name(), 0L)
                + patients.getOrDefault(IdentityStatus.VALIDEE.name(), 0L)
                + patients.getOrDefault(IdentityStatus.QUALIFIEE.name(), 0L);
        List<Category> statuses = Arrays.stream(IdentityStatus.values())
                .map(status -> new Category(status.name(), patients.getOrDefault(status.name(), 0L)))
                .toList();
        Long ipps = jdbc.queryForObject("SELECT COUNT(*) FROM local_identifier", Long.class);

        Map<LocalDate, Map<String, Long>> operations = jdbc.query("""
                SELECT DATE(created_at) AS jour, action, COUNT(*) AS total
                FROM identity_merge_log
                WHERE created_at >= ? AND created_at < ?
                GROUP BY DATE(created_at), action
                """, rs -> {
                    Map<LocalDate, Map<String, Long>> counts = new HashMap<>();
                    while (rs.next()) {
                        counts.computeIfAbsent(rs.getObject("jour", LocalDate.class), day -> new HashMap<>())
                                .put(rs.getString("action"), rs.getLong("total"));
                    }
                    return counts;
                }, start.atStartOfDay(), end.atStartOfDay());
        List<Map<String, Object>> points = start.datesUntil(end).map(day -> {
            Map<String, Long> counts = operations.getOrDefault(day, Map.of());
            return Map.<String, Object>of("jour", day.toString(),
                    "MERGE", counts.getOrDefault(MergeAction.MERGE.name(), 0L),
                    "SPLIT", counts.getOrDefault(MergeAction.SPLIT.name(), 0L));
        }).toList();

        return new StatsResponse("identite", now.toString(), List.of(
                new Element("identites_actives", "Identités actives", "kpi",
                        Map.of("valeur", active, "unite", "identites")),
                new Element("identites_par_statut", "Identités par statut", "barres",
                        Map.of("categories", statuses)),
                new Element("ipp_rattaches", "IPP rattachés", "kpi",
                        Map.of("valeur", ipps, "unite", "rattachements")),
                new Element("operations_identitovigilance", "Fusions et annulations de fusion", "courbe",
                        Map.of("periode", period, "points", points))));
    }
}
