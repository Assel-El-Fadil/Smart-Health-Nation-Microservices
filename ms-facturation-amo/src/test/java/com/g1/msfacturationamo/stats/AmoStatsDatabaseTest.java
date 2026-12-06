package com.g1.msfacturationamo.stats;

import com.g1.msfacturationamo.support.TestPostgres;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = {"eureka.client.enabled=false", "facturation.kafka.enabled=false"})
@EnabledIf(value = "com.g1.msfacturationamo.support.TestPostgres#available", disabledReason = TestPostgres.DISABLED_REASON)
@Transactional
class AmoStatsDatabaseTest {

    @Autowired private JdbcTemplate jdbc;
    @Autowired private AmoStatsService service;

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        TestPostgres.register(registry);
    }

    @Test
    void combinesFseAndPaymentsInTheUtcWindowWithoutStubRecords() {
        Instant now = Instant.parse("2020-12-05T09:00:00Z");
        long backlog = (long) service.generate(now).elements().get(6).donnees().get("valeur");
        jdbc.execute("SET LOCAL TIME ZONE 'Africa/Casablanca'");
        jdbc.update("""
                INSERT INTO fse_consultation
                    (fse_id, consultation_id, idempotency_key, payload_hash, ins, date_consultation, code_ngap,
                     montant_facture, inpe_praticien, statut_fse, mode, part_amo_remboursee, created_at)
                VALUES
                    ('stats-c', 'c', 'stats-c', 'hash', 'test', '2020-11-27', 'CG', 200, 'test', 'PAID',
                     'REAL', 140, '2020-11-28T00:00:00Z'),
                    ('stats-stub', 's', 'stats-stub', 'hash', 'test', '2020-12-04', 'CG', 999, 'test', 'PAID',
                     'STUB', 999, '2020-12-04T22:00:00Z'),
                    ('stats-out', 'o', 'stats-out', 'hash', 'test', '2020-12-05', 'CG', 999, 'test', 'RECUE',
                     'REAL', NULL, '2020-12-05T00:00:00Z')
                """);
        jdbc.update("""
                INSERT INTO fse_pharmacy
                    (fse_id, dispensation_id, idempotency_key, payload_hash, ins, prescription_reference,
                     date_dispensation, code_produit, quantite, montant_facture, statut_fse, created_at)
                VALUES ('stats-p', 'p', 'stats-p', 'hash', 'test', 'test', '2020-12-04', 'P', 1, 90,
                        'REJECTED', '2020-12-04T23:30:00Z')
                """);
        jdbc.update("""
                INSERT INTO payment_trace (fse_id, payment_reference, status, event_id, processed_at) VALUES
                    ('stats-c', 'stats-c-pay', 'PAID', gen_random_uuid(), '2020-11-28T08:30:00Z'),
                    ('stats-stub', 'stats-stub-pay', 'PAID', gen_random_uuid(), '2020-12-04T23:00:00Z'),
                    ('stats-p', 'stats-p-pay', 'REJECTED', gen_random_uuid(), '2020-12-04T23:45:00Z')
                """);
        jdbc.update("""
                INSERT INTO outbox_event (id, aggregate_type, aggregate_id, event_type, payload, published_at)
                VALUES (gen_random_uuid(), 'Fse', 'stats-c', 'fse.validee', '{}', NULL),
                       (gen_random_uuid(), 'Fse', 'stats-p', 'fse.validee', '{}', now()),
                       (gen_random_uuid(), 'Fse', 'stats-p', 'autre', '{}', NULL)
                """);

        var elements = service.generate(now).elements();
        List<?> points = (List<?>) elements.get(1).donnees().get("points");
        assertThat(points).hasSize(7);
        assertThat(points.getFirst()).isEqualTo(Map.of("jour", "2020-11-28", "consultation", 1L, "pharmacie", 0L));
        assertThat(points.getLast()).isEqualTo(Map.of("jour", "2020-12-04", "consultation", 0L, "pharmacie", 1L));
        assertThat((BigDecimal) elements.get(2).donnees().get("valeur")).isEqualByComparingTo("290.00");
        assertThat((BigDecimal) elements.get(3).donnees().get("valeur")).isEqualByComparingTo("140.00");
        assertThat(elements.get(3).donnees().get("effectif")).isEqualTo(1L);
        assertThat(elements.get(4).donnees().get("categories")).isEqualTo(List.of(
                new StatsResponse.Category("PAID", 1), new StatsResponse.Category("REJECTED", 1)));
        assertThat((BigDecimal) elements.get(5).donnees().get("valeur")).isEqualByComparingTo("8.5");
        assertThat(elements.get(5).donnees().get("effectif")).isEqualTo(1L);
        assertThat(elements.get(6).donnees().get("valeur")).isEqualTo(backlog + 1L);
    }
}
