package com.g1.msfacturationamo.integration;

import com.g1.msfacturationamo.outbox.OutboxRelayScheduler;
import com.g1.msfacturationamo.support.TestKafka;
import com.g1.msfacturationamo.support.TestPostgres;
import com.g1.msfacturationamo.web.dto.InsEligibility;
import com.g1.msfacturationamo.web.dto.LiquidationResult;
import com.g1.msfacturationamo.web.dto.PrescriptionVerification;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.ConsumerRecords;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.kafka.KafkaContainer;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Verifies outbox relay resilience against real Kafka unavailability:
 * when the broker is unreachable, rows stay unpublished and {@code attempts}/{@code last_error}
 * are updated; once the broker recovers, the next relay cycle delivers the event.
 */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.MOCK,
        properties = {
                "eureka.client.enabled=false",
                "spring.security.oauth2.resourceserver.jwt.jwk-set-uri=http://localhost/oauth2/jwks",
                "facturation.kafka.enabled=true",
                "facturation.kafka.relay.fixed-delay-ms=600000",
                "facturation.kafka.relay.send-timeout-ms=1500",
                "spring.kafka.producer.properties.max.block.ms=1000",
                "spring.kafka.producer.properties.request.timeout.ms=1000",
                "spring.kafka.producer.properties.delivery.timeout.ms=1200",
                "spring.kafka.producer.retries=0"
        })
@AutoConfigureMockMvc
@ActiveProfiles("dev")
@EnabledIf(value = "com.g1.msfacturationamo.support.TestKafka#available", disabledReason = TestKafka.DISABLED_REASON)
class OutboxBrokerUnavailableIntegrationTest {

    private static final String PREFIX = "LOT2BILL-BRK-";
    private static final String INS = "INS-MA-2026-BRKTEST";
    private static KafkaContainer dedicatedKafka;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private OutboxRelayScheduler outboxRelayScheduler;

    @MockBean
    private IdentityInsClient identityInsClient;

    @MockBean
    private PrescriptionVerificationPort prescriptionVerificationPort;

    @MockBean
    private LiquidationPort liquidationPort;

    @DynamicPropertySource
    static void containers(DynamicPropertyRegistry registry) {
        TestPostgres.register(registry);
        dedicatedKafka = TestKafka.newDedicatedContainer();
        registry.add("spring.kafka.bootstrap-servers", dedicatedKafka::getBootstrapServers);
    }

    @AfterAll
    static void stopDedicatedKafka() {
        if (dedicatedKafka != null) {
            dedicatedKafka.stop();
        }
    }

    @BeforeEach
    void setUp() {
        lenient().when(identityInsClient.verify(anyString()))
                .thenReturn(new InsEligibility(INS, "QUALIFIEE", true, "CNSS", false));
        lenient().when(prescriptionVerificationPort.verify(anyString()))
                .thenReturn(new PrescriptionVerification(true, null));
        lenient().when(liquidationPort.liquidate(any()))
                .thenReturn(new LiquidationResult(
                        "LIQUIDEE",
                        new BigDecimal("20.00"),
                        new BigDecimal("1.0000"),
                        new BigDecimal("20.00"),
                        new BigDecimal("4.50"),
                        "LIQ-BRK-1"));
        cleanRows();
    }

    @AfterEach
    void cleanRows() {
        jdbcTemplate.update("delete from outbox_event where aggregate_id like ?", PREFIX + "%");
        jdbcTemplate.update("delete from fse_pharmacy where fse_id like ?", PREFIX + "%");
    }

    @Test
    @WithMockUser(roles = "PHARMACIEN")
    void brokerUnavailableIncrementsAttemptsThenDeliversWhenRecovered() throws Exception {
        String fseId = PREFIX + "RECOVERY-1";
        String body = """
                {
                  "dispensation_id": "LOT2BILL-BRK-DISP-1",
                  "fse_id": "%s",
                  "ins": "%s",
                  "prescription_reference": "ORD-2026-00001",
                  "date_dispensation": "2026-11-28",
                  "code_produit": "CIP-3400930123456",
                  "quantite": 2,
                  "montant_facture": 24.50,
                  "establishment_code": "PHARMACIE_RABAT_014",
                  "organisme_amo": "CNSS",
                  "inpe_pharmacien": "INPE-PH-00881"
                }
                """.formatted(fseId, INS);

        mockMvc.perform(post("/api/v1/fse/pharmacy")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("Idempotency-Key", "LOT2BILL-BRK-DISP-1")
                        .header("X-Correlation-ID", "corr-brk-1")
                        .content(body))
                .andExpect(status().isOk());

        // Freeze the Kafka broker to simulate broker outage without changing bootstrap-servers port.
        dedicatedKafka.getDockerClient().pauseContainerCmd(dedicatedKafka.getContainerId()).exec();
        try {
            int publishedWhileDown = outboxRelayScheduler.pollOnce();
            assertThat(publishedWhileDown).isZero();

            Map<String, Object> failedRow = jdbcTemplate.queryForMap(
                    "select published_at, attempts, last_error from outbox_event where aggregate_id = ?",
                    fseId);
            assertThat(failedRow.get("published_at")).isNull();
            assertThat(failedRow.get("attempts")).isEqualTo(1);
            assertThat((String) failedRow.get("last_error")).isNotBlank();
        } finally {
            dedicatedKafka.getDockerClient().unpauseContainerCmd(dedicatedKafka.getContainerId()).exec();
        }

        // Once the broker is unpaused, the next poll delivers the pending row.
        int publishedAfterRecovery = outboxRelayScheduler.pollOnce();
        assertThat(publishedAfterRecovery).isEqualTo(1);

        Map<String, Object> recoveredRow = jdbcTemplate.queryForMap(
                "select published_at, attempts, last_error from outbox_event where aggregate_id = ?",
                fseId);
        assertThat(recoveredRow.get("published_at")).isNotNull();
        assertThat(recoveredRow.get("attempts")).isEqualTo(1);
        assertThat(recoveredRow.get("last_error")).isNull();

        try (KafkaConsumer<String, String> consumer = new KafkaConsumer<>(Map.of(
                ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, dedicatedKafka.getBootstrapServers(),
                ConsumerConfig.GROUP_ID_CONFIG, "it-brk-verifier-" + UUID.randomUUID(),
                ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest",
                ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class,
                ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class))) {
            consumer.subscribe(List.of("fse.validee"));
            long deadline = System.nanoTime() + Duration.ofSeconds(10).toNanos();
            boolean found = false;
            while (System.nanoTime() < deadline && !found) {
                ConsumerRecords<String, String> records = consumer.poll(Duration.ofMillis(200));
                for (ConsumerRecord<String, String> record : records) {
                    if (fseId.equals(record.key())) {
                        found = true;
                        break;
                    }
                }
            }
            assertThat(found).isTrue();
        }
    }
}
