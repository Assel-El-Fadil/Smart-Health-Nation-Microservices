package com.g1.msidentiteins.stats;

import com.g1.msidentiteins.support.TestDatabase;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = "eureka.client.enabled=false")
@ActiveProfiles("dev")
@EnabledIf(value = "com.g1.msidentiteins.support.TestDatabase#available", disabledReason = TestDatabase.DISABLED_REASON)
@Transactional
class IdentityStatsDatabaseTest {

    @Autowired private JdbcTemplate jdbc;
    @Autowired private IdentityStatsService service;

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        TestDatabase.register(registry);
    }

    @Test
    void aggregatesStockAndExcludesCurrentUtcDay() {
        Instant now = Instant.parse("2020-12-05T02:00:00Z");
        StatsResponse before = service.generate(now);
        jdbc.update("""
                INSERT INTO patient (ins, nom, prenom, statut) VALUES
                ('stats-active', 'Test', 'Test', 'QUALIFIEE'), ('stats-merged', 'Test', 'Test', 'FUSIONNEE')
                """);
        jdbc.update("""
                INSERT INTO local_identifier (establishment_code, ipp, patient_id)
                SELECT 'STATS', 'STATS-IPP', id FROM patient WHERE ins = 'stats-active'
                """);
        jdbc.update("""
                INSERT INTO identity_merge_log (action, source_ins, target_ins, motif, acteur, created_at) VALUES
                ('MERGE', 'stats-merged', 'stats-active', 'test', 'test', '2020-11-28 00:00:00'),
                ('SPLIT', 'stats-merged', 'stats-active', 'test', 'test', '2020-12-04 23:59:59'),
                ('MERGE', 'stats-merged', 'stats-active', 'test', 'test', '2020-12-05 00:00:00')
                """);

        StatsResponse after = service.generate(now);
        assertThat(value(after, 0)).isEqualTo(value(before, 0) + 1);
        assertThat(value(after, 2)).isEqualTo(value(before, 2) + 1);
        List<?> points = (List<?>) after.elements().get(3).donnees().get("points");
        assertThat(points).hasSize(7);
        assertThat(points.getFirst()).isEqualTo(Map.of("jour", "2020-11-28", "MERGE", 1L, "SPLIT", 0L));
        assertThat(points.getLast()).isEqualTo(Map.of("jour", "2020-12-04", "MERGE", 0L, "SPLIT", 1L));
    }

    private static long value(StatsResponse response, int index) {
        return (long) response.elements().get(index).donnees().get("valeur");
    }
}
