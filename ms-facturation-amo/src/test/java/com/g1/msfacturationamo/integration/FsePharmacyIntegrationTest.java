package com.g1.msfacturationamo.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.g1.msfacturationamo.support.TestPostgres;
import com.g1.msfacturationamo.service.PostFsePharmacyService;
import com.g1.msfacturationamo.web.ApiException;
import com.g1.msfacturationamo.web.dto.InsEligibility;
import com.g1.msfacturationamo.web.dto.LiquidationResult;
import com.g1.msfacturationamo.web.dto.PharmacyDispensationRequest;
import com.g1.msfacturationamo.web.dto.PrescriptionVerification;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.math.BigDecimal;
import java.sql.Date;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * POST /api/v1/fse/pharmacy over the real MockMvc stack, real PostgreSQL, real Flyway migration,
 * real JPA entity/repository/store/service and real (dev) stubs. Only the two external boundaries
 * are mocked: the identity HTTP call and the liquidation calculation. The class is reported as
 * SKIPPED when neither Docker nor an external {@code IT_DB_*} database is available.
 */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.MOCK,
        properties = {
                "eureka.client.enabled=false",
                "spring.security.oauth2.resourceserver.jwt.jwk-set-uri=http://localhost/oauth2/jwks"
        })
@AutoConfigureMockMvc
@ActiveProfiles("dev")
@EnabledIf(value = "com.g1.msfacturationamo.support.TestPostgres#available", disabledReason = TestPostgres.DISABLED_REASON)
class FsePharmacyIntegrationTest {

    private static final String INS = "INS-MA-2026-LOT2BILL";
    private static final String PRESCRIPTION = "ORD-2026-00001";
    private static final String DELETE_OWN_ROWS = "delete from fse_pharmacy where fse_id like 'LOT2BILL-%'";

    @Autowired
    private PostFsePharmacyService pharmacyService;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @MockBean
    private IdentityInsClient identityInsClient;

    @MockBean
    private PrescriptionVerificationPort prescriptionVerificationPort;

    @MockBean
    private LiquidationPort liquidationPort;

    @DynamicPropertySource
    static void postgres(DynamicPropertyRegistry registry) {
        TestPostgres.register(registry);
    }

    @BeforeEach
    void cleanAndStub() {
        reset(identityInsClient, prescriptionVerificationPort, liquidationPort);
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
                        "LIQ-1"));
        jdbcTemplate.update(DELETE_OWN_ROWS);
    }

    @AfterEach
    void cleanAfter() {
        jdbcTemplate.update(DELETE_OWN_ROWS);
    }

    @Test
    void flywayV1AndSchemaValidationAreActive() {
        List<String> versions = jdbcTemplate.queryForList(
                "select version from flyway_schema_history where success = true", String.class);
        assertThat(versions).contains("1", "10");

        Integer tableCount = jdbcTemplate.queryForObject(
                "select count(*) from information_schema.tables "
                        + "where table_schema = current_schema() and table_name = 'fse_pharmacy'",
                Integer.class);
        assertThat(tableCount).isEqualTo(1);
        // Spring context startup itself proves spring.jpa.hibernate.ddl-auto=validate is satisfied.
    }

    @Test
    @WithMockUser(roles = "PHARMACIEN")
    void createsValidatesAndReplaysIdempotently() throws Exception {
        PharmacyDispensationRequest request = request(
                "LOT2BILL-CREATE", "LOT2BILL-DISP-CREATE", new BigDecimal("24.50"));

        ResultActions creation = submit(request, "LOT2BILL-KEY-1", "lot2bill-corr-1");
        creation.andExpect(status().isOk())
                .andExpect(jsonPath("$.statut_fse").value("VALIDEE"))
                .andExpect(jsonPath("$.statut_liquidation").value("LIQUIDEE"))
                .andExpect(jsonPath("$.mode").value("REAL"))
                .andExpect(jsonPath("$.idempotent").value(false))
                .andExpect(jsonPath("$.correlation_id").value("lot2bill-corr-1"));

        JsonNode created = objectMapper.readTree(creation.andReturn().getResponse().getContentAsString());
        assertThat(created.path("fse_id").asText()).isEqualTo("LOT2BILL-CREATE");
        assertThat(created.path("base_tnr").decimalValue()).isEqualByComparingTo("20.00");
        assertThat(created.path("taux_amo_applique").decimalValue()).isEqualByComparingTo("1.0000");
        assertThat(created.path("part_amo_remboursee").decimalValue()).isEqualByComparingTo("20.00");
        assertThat(created.path("reste_a_charge").decimalValue()).isEqualByComparingTo("4.50");
        assertThat(row("LOT2BILL-CREATE")).containsEntry("statut_fse", "VALIDEE");

        ResultActions replay = submit(request, "LOT2BILL-KEY-1", "lot2bill-corr-2");
        replay.andExpect(status().isOk())
                .andExpect(jsonPath("$.statut_fse").value("VALIDEE"))
                .andExpect(jsonPath("$.idempotent").value(true));
        JsonNode replayed = objectMapper.readTree(replay.andReturn().getResponse().getContentAsString());
        assertThat(replayed.path("correlation_id").asText()).isEqualTo("lot2bill-corr-1");

        verify(identityInsClient, times(1)).verify(anyString());
        verify(prescriptionVerificationPort, times(1)).verify(anyString());
        verify(liquidationPort, times(1)).liquidate(any());
    }

    @Test
    @WithMockUser(roles = "PHARMACIEN")
    void sameKeyDifferentPayloadIsConflict() throws Exception {
        PharmacyDispensationRequest original = request(
                "LOT2BILL-CONFLICT", "LOT2BILL-DISP-CONFLICT", new BigDecimal("24.50"));
        submit(original, "LOT2BILL-KEY-2", "lot2bill-corr-3").andExpect(status().isOk());

        PharmacyDispensationRequest altered = withAmount(original, new BigDecimal("99.00"));
        submit(altered, "LOT2BILL-KEY-2", "lot2bill-corr-4")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONFLIT_IDEMPOTENCE"));
    }

    @Test
    @WithMockUser(roles = "PHARMACIEN")
    void unknownInsIsRejectedAndPersisted() throws Exception {
        when(identityInsClient.verify(anyString()))
                .thenThrow(new ApiException(HttpStatus.NOT_FOUND, "INS_INCONNU", "INS inconnu."));

        submit(request("LOT2BILL-UNKNOWN", "LOT2BILL-DISP-UNKNOWN", new BigDecimal("24.50")),
                "LOT2BILL-KEY-3", "lot2bill-corr-5")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("INS_INCONNU"));

        assertThat(row("LOT2BILL-UNKNOWN"))
                .containsEntry("statut_fse", "REJETEE")
                .containsEntry("error_code", "INS_INCONNU");
    }

    @Test
    @WithMockUser(roles = "PHARMACIEN")
    void closedRightsAreRejectedAndPersisted() throws Exception {
        when(identityInsClient.verify(anyString()))
                .thenReturn(new InsEligibility(INS, "QUALIFIEE", false, "CNSS", false));

        submit(request("LOT2BILL-CLOSED", "LOT2BILL-DISP-CLOSED", new BigDecimal("24.50")),
                "LOT2BILL-KEY-4", "lot2bill-corr-6")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("DROITS_FERMES"));

        assertThat(row("LOT2BILL-CLOSED"))
                .containsEntry("statut_fse", "REJETEE")
                .containsEntry("error_code", "DROITS_FERMES");
    }

    @Test
    void uniqueSourceAndIdempotencyConstraintIsEnforced() {
        insertDirect("LOT2BILL-UNIQUE-1", "LOT2BILL-DISP-UNIQUE-1", "LOT2BILL-UNIQUE");

        assertThatThrownBy(() ->
                insertDirect("LOT2BILL-UNIQUE-2", "LOT2BILL-DISP-UNIQUE-2", "LOT2BILL-UNIQUE"))
                .isInstanceOfAny(DataIntegrityViolationException.class, DuplicateKeyException.class);
    }

    @Test
    void kafkaReplayCreatesOneFseAndRollsBackWhenMachineVerificationFails() {
        var received = request("LOT2BILL-KAFKA", "DISP-KAFKA-001", new BigDecimal("24.50"));
        assertThatThrownBy(() -> pharmacyService.submitFromKafka(received, () -> {
            throw new IllegalStateException("DPI indisponible.");
        })).isInstanceOf(IllegalStateException.class);
        assertThat(jdbcTemplate.queryForObject(
                "select count(*) from fse_pharmacy where fse_id = ?", Integer.class, received.fseId())).isZero();

        var response = pharmacyService.submitFromKafka(received,
                () -> new PostFsePharmacyService.DispensationVerification(
                        new InsEligibility(INS, "QUALIFIEE", true, "CNSS", false),
                        new PrescriptionVerification(true, null)));
        assertThat(response.statutFse()).isEqualTo("VALIDEE");
        var replay = pharmacyService.submitFromKafka(received, () -> {
            throw new AssertionError("Un rejeu reconnu ne doit pas rappeler le DPI.");
        });
        assertThat(replay.idempotent()).isTrue();
        assertThat(jdbcTemplate.queryForObject(
                "select count(*) from fse_pharmacy where fse_id = ?", Integer.class, received.fseId())).isEqualTo(1);
    }

    private ResultActions submit(PharmacyDispensationRequest request, String key, String correlationId)
            throws Exception {
        return mockMvc.perform(post("/api/v1/fse/pharmacy")
                .contentType(MediaType.APPLICATION_JSON)
                .header("Idempotency-Key", key)
                .header("X-Correlation-ID", correlationId)
                .content(objectMapper.writeValueAsString(request)));
    }

    private static PharmacyDispensationRequest request(String fseId, String dispensationId, BigDecimal amount) {
        return new PharmacyDispensationRequest(
                dispensationId, fseId, INS, PRESCRIPTION,
                LocalDate.of(2026, 11, 28), "CIP-3400930123456", 2, amount,
                "PHARMACIE_RABAT_014", "CNSS", "INPE-PH-00881");
    }

    private static PharmacyDispensationRequest withAmount(
            PharmacyDispensationRequest original, BigDecimal amount) {
        return new PharmacyDispensationRequest(
                original.dispensationId(), original.fseId(), original.ins(),
                original.prescriptionReference(), original.dateDispensation(), original.codeProduit(),
                original.quantite(), amount, original.establishmentCode(), original.organismeAmo(),
                original.inpePharmacien());
    }

    private Map<String, Object> row(String fseId) {
        return jdbcTemplate.queryForMap(
                "select statut_fse, error_code, statut_liquidation, mode, correlation_id "
                        + "from fse_pharmacy where fse_id = ?",
                fseId);
    }

    /** Direct insert exercising the Flyway unique (source_system, idempotency_key) constraint. */
    private void insertDirect(String fseId, String dispensationId, String idempotencyKey) {
        jdbcTemplate.update(
                "insert into fse_pharmacy (fse_id, dispensation_id, idempotency_key, payload_hash, "
                        + "source_system, ins, prescription_reference, date_dispensation, code_produit, "
                        + "quantite, montant_facture, statut_fse, mode) "
                        + "values (?, ?, ?, ?, 'PHARMACY_SENTINEL', ?, ?, ?, ?, ?, ?, 'RECUE', 'REAL')",
                fseId, dispensationId, idempotencyKey, "a".repeat(64), INS, PRESCRIPTION,
                Date.valueOf("2026-11-28"), "CIP-3400930123456", 1, new BigDecimal("10.00"));
    }
}
