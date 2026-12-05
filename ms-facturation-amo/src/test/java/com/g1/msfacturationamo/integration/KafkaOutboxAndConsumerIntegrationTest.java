package com.g1.msfacturationamo.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.g1.msfacturationamo.outbox.OutboxRelayScheduler;
import com.g1.msfacturationamo.payment.PaymentTraceRepository;
import com.g1.msfacturationamo.payment.ProcessedEventRepository;
import com.g1.msfacturationamo.support.TestKafka;
import com.g1.msfacturationamo.support.TestPostgres;
import com.g1.msfacturationamo.web.dto.InsEligibility;
import com.g1.msfacturationamo.web.dto.LiquidationResult;
import com.g1.msfacturationamo.web.dto.PharmacyDispensationRequest;
import com.g1.msfacturationamo.web.dto.PrescriptionVerification;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.ConsumerRecords;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.serialization.StringDeserializer;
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
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BooleanSupplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * End-to-end integration tests with real PostgreSQL 16 (Flyway V1/V10/V11) and real
 * Apache Kafka (KRaft) via Testcontainers. No mocks are used for DB, outbox, relay, or consumer.
 */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.MOCK,
        properties = {
                "eureka.client.enabled=false",
                "spring.security.oauth2.resourceserver.jwt.jwk-set-uri=http://localhost/oauth2/jwks",
                "facturation.kafka.enabled=true",
                "facturation.kafka.relay.fixed-delay-ms=600000",
                "facturation.kafka.consumer.retry-interval-ms=100",
                "facturation.kafka.consumer.max-retries=2"
        })
@AutoConfigureMockMvc
@ActiveProfiles("dev")
@EnabledIf(value = "com.g1.msfacturationamo.support.TestKafka#available", disabledReason = TestKafka.DISABLED_REASON)
class KafkaOutboxAndConsumerIntegrationTest {

    private static final String INS = "INS-MA-2026-KFKTEST";
    private static final String PREFIX = "LOT2BILL-KFK-";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private OutboxRelayScheduler outboxRelayScheduler;

    @Autowired
    private KafkaTemplate<String, String> kafkaTemplate;

    @Autowired
    private ProcessedEventRepository processedEventRepository;

    @Autowired
    private PaymentTraceRepository paymentTraceRepository;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @MockBean
    private IdentityInsClient identityInsClient;

    @MockBean
    private PrescriptionVerificationPort prescriptionVerificationPort;

    @MockBean
    private LiquidationPort liquidationPort;

    @DynamicPropertySource
    static void containers(DynamicPropertyRegistry registry) {
        TestPostgres.register(registry);
        TestKafka.register(registry);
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
                        "LIQ-KFK-1"));
        cleanTestRows();
    }

    @AfterEach
    void tearDown() {
        jdbcTemplate.execute("DROP TRIGGER IF EXISTS trg_fail_outbox_test ON outbox_event");
        jdbcTemplate.execute("DROP FUNCTION IF EXISTS fn_fail_outbox_test()");
        cleanTestRows();
    }

    @Test
    void nativeInsertIgnoreQueriesReturnExpectedRowCounts() {
        UUID eventId = UUID.randomUUID();
        String payRef = PREFIX + "PAY-REF-NATIVE";

        Integer firstEvent = transactionTemplate.execute(tx ->
                processedEventRepository.insertIgnore(eventId, "paiement.ordonne", Instant.now()));
        Integer secondEvent = transactionTemplate.execute(tx ->
                processedEventRepository.insertIgnore(eventId, "paiement.ordonne", Instant.now()));

        assertThat(firstEvent).isEqualTo(1);
        assertThat(secondEvent).isEqualTo(0);

        Integer firstTrace = transactionTemplate.execute(tx ->
                paymentTraceRepository.insertIgnore(
                        PREFIX + "FSE-NATIVE", payRef, "PAID", new BigDecimal("20.00"), null, eventId, Instant.now()));
        Integer secondTrace = transactionTemplate.execute(tx ->
                paymentTraceRepository.insertIgnore(
                        PREFIX + "FSE-NATIVE", payRef, "PAID", new BigDecimal("20.00"), null, UUID.randomUUID(), Instant.now()));

        assertThat(firstTrace).isEqualTo(1);
        assertThat(secondTrace).isEqualTo(0);
    }

    @Test
    @WithMockUser(roles = "PHARMACIEN")
    void fseAndOutboxCommitAtomicallyAndRelayPublishesToKafka() throws Exception {
        String fseId = PREFIX + "ATOMIC-1";
        submitFse(fseId, PREFIX + "DISP-1", "corr-kfk-1")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statut_fse").value("VALIDEE"));

        Map<String, Object> outboxRow = jdbcTemplate.queryForMap(
                "select id, aggregate_type, aggregate_id, event_type, version, payload::text as payload, "
                        + "published_at, attempts from outbox_event where aggregate_id = ?",
                fseId);
        assertThat(outboxRow.get("aggregate_type")).isEqualTo("FsePharmacy");
        assertThat(outboxRow.get("event_type")).isEqualTo("fse.validee");
        assertThat(outboxRow.get("version")).isEqualTo(1);
        assertThat(outboxRow.get("published_at")).isNull();
        assertThat(outboxRow.get("attempts")).isEqualTo(0);

        JsonNode envelope = objectMapper.readTree((String) outboxRow.get("payload"));
        assertThat(envelope.get("fse_id").asText()).isEqualTo(fseId);
        assertThat(envelope.get("type").asText()).isEqualTo("fse.validee");
        assertThat(envelope.get("version").asInt()).isEqualTo(1);
        assertThat(envelope.get("type_fse").asText()).isEqualTo("PHARMACY");
        assertThat(envelope.get("inpe").asText()).isEqualTo("INPE-PH-00881");
        assertThat(envelope.get("date_soins").asText()).isEqualTo("2026-11-28");
        assertThat(envelope.get("montant_total").decimalValue()).isEqualByComparingTo("24.50");
        assertThat(envelope.get("correlation_id").asText()).isEqualTo("corr-kfk-1");

        try (KafkaConsumer<String, String> consumer = newConsumer("fse.validee")) {
            int published = outboxRelayScheduler.pollOnce();
            assertThat(published).isGreaterThanOrEqualTo(1);

            Map<String, Object> afterRelay = jdbcTemplate.queryForMap(
                    "select published_at, attempts, last_error from outbox_event where aggregate_id = ?",
                    fseId);
            assertThat(afterRelay.get("published_at")).isNotNull();
            assertThat(afterRelay.get("last_error")).isNull();

            ConsumerRecord<String, String> record = awaitRecord(
                    consumer, Duration.ofSeconds(10), r -> fseId.equals(r.key()));
            assertThat(record.key()).isEqualTo(fseId);
            JsonNode consumed = objectMapper.readTree(record.value());
            assertThat(consumed.get("event_id").asText()).isEqualTo(envelope.get("event_id").asText());
        }
    }

    @Test
    @WithMockUser(roles = "PHARMACIEN")
    void outboxInsertFailureRollsBackFseFinalizationAtomically() throws Exception {
        String fseId = PREFIX + "ROLLBACK";
        jdbcTemplate.execute("""
                CREATE OR REPLACE FUNCTION fn_fail_outbox_test() RETURNS trigger AS $$
                BEGIN
                    IF NEW.aggregate_id = 'LOT2BILL-KFK-ROLLBACK' THEN
                        RAISE EXCEPTION 'simulated outbox failure';
                    END IF;
                    RETURN NEW;
                END;
                $$ LANGUAGE plpgsql;
                """);
        jdbcTemplate.execute("""
                CREATE TRIGGER trg_fail_outbox_test
                BEFORE INSERT ON outbox_event
                FOR EACH ROW EXECUTE FUNCTION fn_fail_outbox_test();
                """);

        submitFse(fseId, PREFIX + "DISP-ROLLBACK", "corr-rollback")
                .andExpect(status().isInternalServerError());

        Map<String, Object> fseRow = jdbcTemplate.queryForMap(
                "select statut_fse, liquidation_id, base_tnr from fse_pharmacy where fse_id = ?",
                fseId);
        assertThat(fseRow.get("statut_fse")).isEqualTo("RECUE");
        assertThat(fseRow.get("liquidation_id")).isNull();
        assertThat(fseRow.get("base_tnr")).isNull();

        Integer outboxCount = jdbcTemplate.queryForObject(
                "select count(*) from outbox_event where aggregate_id = ?", Integer.class, fseId);
        assertThat(outboxCount).isZero();
    }

    @Test
    @WithMockUser(roles = "PHARMACIEN")
    void consumerHandlesPaidAndDuplicateEventIdProducesSingleTrace() throws Exception {
        String fseId = PREFIX + "PAID-DUP-EVT";
        submitFse(fseId, PREFIX + "DISP-PAID-1", "corr-paid-1").andExpect(status().isOk());

        UUID eventId = UUID.randomUUID();
        String payRef = PREFIX + "PAY-1";
        String payload = paymentJson(eventId, fseId, payRef, "PAID", "20.00", null);

        kafkaTemplate.send("paiement.ordonne", fseId, payload).get();
        kafkaTemplate.send("paiement.ordonne", fseId, payload).get();

        awaitCondition(Duration.ofSeconds(10), () -> "PAID".equals(fseStatus(fseId)));
        // Give the listener a moment to process the duplicate 2nd delivery too.
        Thread.sleep(400);

        assertThat(fseStatus(fseId)).isEqualTo("PAID");
        assertThat(paymentTraceCountByFse(fseId)).isEqualTo(1);
        assertThat(processedEventCount(eventId)).isEqualTo(1);
    }

    @Test
    @WithMockUser(roles = "PHARMACIEN")
    void consumerHandlesSamePaymentReferenceWithDifferentEventIdWithoutSecondTrace() throws Exception {
        String fseA = PREFIX + "DUP-REF-A";
        String fseB = PREFIX + "DUP-REF-B";
        submitFse(fseA, PREFIX + "DISP-DUP-REF-A", "corr-ref-a").andExpect(status().isOk());
        submitFse(fseB, PREFIX + "DISP-DUP-REF-B", "corr-ref-b").andExpect(status().isOk());

        String sharedPayRef = PREFIX + "PAY-SHARED";
        UUID firstEventId = UUID.randomUUID();
        kafkaTemplate.send("paiement.ordonne", fseA,
                paymentJson(firstEventId, fseA, sharedPayRef, "PAID", "20.00", null)).get();
        awaitCondition(Duration.ofSeconds(10), () -> "PAID".equals(fseStatus(fseA)));

        UUID secondEventId = UUID.randomUUID();
        kafkaTemplate.send("paiement.ordonne", fseB,
                paymentJson(secondEventId, fseB, sharedPayRef, "PAID", "20.00", null)).get();
        awaitCondition(Duration.ofSeconds(10), () -> processedEventCount(secondEventId) == 1);

        assertThat(paymentTraceCountByRef(sharedPayRef)).isEqualTo(1);
        assertThat(fseStatus(fseB)).isEqualTo("VALIDEE");
    }

    @Test
    @WithMockUser(roles = "PHARMACIEN")
    void consumerHandlesRejectedAndIgnoresIllegalTransitionAfterPaid() throws Exception {
        String fseRejected = PREFIX + "REJECTED";
        submitFse(fseRejected, PREFIX + "DISP-REJ", "corr-rej").andExpect(status().isOk());

        UUID rejEventId = UUID.randomUUID();
        kafkaTemplate.send("paiement.ordonne", fseRejected,
                paymentJson(rejEventId, fseRejected, PREFIX + "PAY-REJ", "REJECTED", "20.00", "RIB invalide")).get();
        awaitCondition(Duration.ofSeconds(10), () -> "REJECTED".equals(fseStatus(fseRejected)));

        Map<String, Object> trace = jdbcTemplate.queryForMap(
                "select status, motif from payment_trace where fse_id = ?", fseRejected);
        assertThat(trace.get("status")).isEqualTo("REJECTED");
        assertThat(trace.get("motif")).isEqualTo("RIB invalide");

        // Now test illegal transition: VALIDEE -> PAID, then PAID -> REJECTED
        String fsePaid = PREFIX + "ILLEGAL";
        submitFse(fsePaid, PREFIX + "DISP-ILL", "corr-ill").andExpect(status().isOk());
        kafkaTemplate.send("paiement.ordonne", fsePaid,
                paymentJson(UUID.randomUUID(), fsePaid, PREFIX + "PAY-ILL-1", "PAID", "20.00", null)).get();
        awaitCondition(Duration.ofSeconds(10), () -> "PAID".equals(fseStatus(fsePaid)));

        UUID illegalEventId = UUID.randomUUID();
        kafkaTemplate.send("paiement.ordonne", fsePaid,
                paymentJson(illegalEventId, fsePaid, PREFIX + "PAY-ILL-2", "REJECTED", "20.00", "Late reject")).get();
        awaitCondition(Duration.ofSeconds(10), () -> processedEventCount(illegalEventId) == 1);

        assertThat(fseStatus(fsePaid)).isEqualTo("PAID");
        assertThat(paymentTraceCountByFse(fsePaid)).isEqualTo(1);
    }

    @Test
    void unknownFseIdRollsBackProcessedEventAndLandsInDlt() throws Exception {
        String unknownFseId = PREFIX + "UNKNOWN-FSE";
        UUID eventId = UUID.randomUUID();
        String payload = paymentJson(eventId, unknownFseId, PREFIX + "PAY-UNK", "PAID", "20.00", null);

        try (KafkaConsumer<String, String> dltConsumer = newDltConsumer()) {
            // Seek to current end BEFORE sending so we only see this test's records.
            kafkaTemplate.send("paiement.ordonne", unknownFseId, payload).get();

            ConsumerRecord<String, String> dltRecord = awaitRecord(
                    dltConsumer, Duration.ofSeconds(15), r -> r.value().contains(eventId.toString()));
            assertThat(dltRecord.value()).contains(unknownFseId);
        }

        assertThat(processedEventCount(eventId)).isZero();
        assertThat(paymentTraceCountByFse(unknownFseId)).isZero();
    }

    @Test
    @WithMockUser(roles = "PHARMACIEN")
    void malformedJsonAndInvalidStatusGoStraightToDlt() throws Exception {
        String fseId = PREFIX + "INVALID-PAYLOAD";
        submitFse(fseId, PREFIX + "DISP-INV", "corr-inv").andExpect(status().isOk());

        String malformed = "{broken-json-" + UUID.randomUUID();
        UUID invalidStatusEventId = UUID.randomUUID();
        String invalidStatusJson = paymentJson(
                invalidStatusEventId, fseId, PREFIX + "PAY-INV", "PENDING", "20.00", null);

        // Open the DLT consumer and seek to the partition end BEFORE sending messages
        // so only THIS test's DLT records are visible (avoids false positives from prior tests).
        try (KafkaConsumer<String, String> dltConsumer = newDltConsumer()) {
            kafkaTemplate.send("paiement.ordonne", fseId, malformed).get();
            kafkaTemplate.send("paiement.ordonne", fseId, invalidStatusJson).get();

            ConsumerRecord<String, String> dltMalformed = awaitRecord(
                    dltConsumer, Duration.ofSeconds(15), r -> malformed.equals(r.value()));
            assertThat(dltMalformed.value()).isEqualTo(malformed);

            ConsumerRecord<String, String> dltInvalidStatus = awaitRecord(
                    dltConsumer, Duration.ofSeconds(15),
                    r -> r.value().contains(invalidStatusEventId.toString()));
            assertThat(dltInvalidStatus.value()).contains("PENDING");
        }

        assertThat(processedEventCount(invalidStatusEventId)).isZero();
        assertThat(fseStatus(fseId)).isEqualTo("VALIDEE");
    }

    // ── Helpers ──────────────────────────────────────────────────────────────

    private org.springframework.test.web.servlet.ResultActions submitFse(
            String fseId, String dispensationId, String correlationId) throws Exception {
        PharmacyDispensationRequest request = new PharmacyDispensationRequest(
                dispensationId, fseId, INS, "ORD-2026-00001",
                LocalDate.of(2026, 11, 28), "CIP-3400930123456", 2, new BigDecimal("24.50"),
                "PHARMACIE_RABAT_014", "CNSS", "INPE-PH-00881");
        return mockMvc.perform(post("/api/v1/fse/pharmacy")
                .contentType(MediaType.APPLICATION_JSON)
                .header("Idempotency-Key", dispensationId)
                .header("X-Correlation-ID", correlationId)
                .content(objectMapper.writeValueAsString(request)));
    }

    private static String paymentJson(
            UUID eventId, String fseId, String paymentReference, String status, String montant, String motif) {
        String motifJson = motif == null ? "null" : "\"" + motif + "\"";
        return """
                {
                  "event_id": "%s",
                  "type": "paiement.ordonne",
                  "version": 1,
                  "occurred_at": "2026-11-29T19:00:00Z",
                  "fse_id": "%s",
                  "payment_reference": "%s",
                  "status": "%s",
                  "montant": %s,
                  "motif": %s
                }
                """.formatted(eventId, fseId, paymentReference, status, montant, motifJson);
    }

    private KafkaConsumer<String, String> newConsumer(String topic) {
        KafkaConsumer<String, String> consumer = new KafkaConsumer<>(Map.of(
                ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, TestKafka.bootstrapServers(),
                ConsumerConfig.GROUP_ID_CONFIG, "it-verifier-" + UUID.randomUUID(),
                ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest",
                ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class,
                ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class));
        consumer.subscribe(List.of(topic));
        return consumer;
    }

    /**
     * Creates a raw Kafka consumer for {@code paiement.ordonne.DLT} positioned at the
     * <em>current end offset</em> of the partition. This avoids reading stale DLT records
     * accumulated by earlier tests in the same JVM context (each test adds records; a
     * subscribe-based consumer would restart from offset 0 and time out before the new
     * records arrive). Using {@code assign} skips the group-coordinator join so the seek
     * takes effect immediately, before the caller sends its test messages.
     */
    private KafkaConsumer<String, String> newDltConsumer() {
        KafkaConsumer<String, String> consumer = new KafkaConsumer<>(Map.of(
                ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, TestKafka.bootstrapServers(),
                ConsumerConfig.GROUP_ID_CONFIG, "it-dlt-" + UUID.randomUUID(),
                ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "latest",
                ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class,
                ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class));
        TopicPartition dltPartition = new TopicPartition("paiement.ordonne.DLT", 0);
        consumer.assign(List.of(dltPartition));
        // Force metadata load, then advance to the current end so we only see new records.
        consumer.poll(Duration.ofMillis(200));
        consumer.seekToEnd(List.of(dltPartition));
        // Materialize the lazy seekToEnd (the seek is applied lazily on the next poll).
        consumer.position(dltPartition);
        return consumer;
    }

    private static ConsumerRecord<String, String> awaitRecord(
            KafkaConsumer<String, String> consumer,
            Duration timeout,
            java.util.function.Predicate<ConsumerRecord<String, String>> predicate) {
        long deadline = System.nanoTime() + timeout.toNanos();
        List<ConsumerRecord<String, String>> seen = new ArrayList<>();
        while (System.nanoTime() < deadline) {
            ConsumerRecords<String, String> records = consumer.poll(Duration.ofMillis(200));
            for (ConsumerRecord<String, String> record : records) {
                seen.add(record);
                if (predicate.test(record)) {
                    return record;
                }
            }
        }
        throw new AssertionError("Timed out waiting for matching Kafka record. Seen count=" + seen.size());
    }

    private static void awaitCondition(Duration timeout, BooleanSupplier condition) throws InterruptedException {
        long deadline = System.nanoTime() + timeout.toNanos();
        while (System.nanoTime() < deadline) {
            if (condition.getAsBoolean()) {
                return;
            }
            Thread.sleep(50);
        }
        throw new AssertionError("Timed out waiting for condition after " + timeout);
    }

    private String fseStatus(String fseId) {
        return jdbcTemplate.queryForObject(
                "select statut_fse from fse_pharmacy where fse_id = ?", String.class, fseId);
    }

    private int paymentTraceCountByFse(String fseId) {
        Integer count = jdbcTemplate.queryForObject(
                "select count(*) from payment_trace where fse_id = ?", Integer.class, fseId);
        return count == null ? 0 : count;
    }

    private int paymentTraceCountByRef(String payRef) {
        Integer count = jdbcTemplate.queryForObject(
                "select count(*) from payment_trace where payment_reference = ?", Integer.class, payRef);
        return count == null ? 0 : count;
    }

    private int processedEventCount(UUID eventId) {
        Integer count = jdbcTemplate.queryForObject(
                "select count(*) from processed_event where event_id = ?", Integer.class, eventId);
        return count == null ? 0 : count;
    }

    private void cleanTestRows() {
        jdbcTemplate.update(
                "delete from processed_event where event_id in "
                        + "(select event_id from payment_trace where fse_id like ?)",
                PREFIX + "%");
        jdbcTemplate.update("delete from payment_trace where fse_id like ?", PREFIX + "%");
        jdbcTemplate.update("delete from outbox_event where aggregate_id like ?", PREFIX + "%");
        jdbcTemplate.update("delete from fse_pharmacy where fse_id like ?", PREFIX + "%");
    }
}
