package com.g1.msfacturationamo.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.g1.msfacturationamo.support.TestPostgres;
import com.g1.msfacturationamo.web.dto.InsEligibility;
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
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Same real PostgreSQL/MockMvc stack as {@link FsePharmacyIntegrationTest}, but LiquidationPort is
 * NOT mocked: the dev stub supplies it. Only the event publisher is mocked so that "no fse.validee
 * event in STUB mode" can be asserted. Class is SKIPPED without Docker or {@code IT_DB_*}.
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
class FsePharmacyStubIntegrationTest {

    private static final String INS = "INS-MA-2026-LOT2BILL";
    private static final String DELETE_OWN_ROWS = "delete from fse_pharmacy where fse_id like 'LOT2BILL-%'";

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
    private FseValidatedEventPublisher eventPublisher;

    @DynamicPropertySource
    static void postgres(DynamicPropertyRegistry registry) {
        TestPostgres.register(registry);
    }

    @BeforeEach
    void cleanAndStub() {
        reset(identityInsClient, prescriptionVerificationPort, eventPublisher);
        lenient().when(identityInsClient.verify(anyString()))
                .thenReturn(new InsEligibility(INS, "QUALIFIEE", true, "CNSS", false));
        lenient().when(prescriptionVerificationPort.verify(anyString()))
                .thenReturn(new PrescriptionVerification(true, null));
        jdbcTemplate.update(DELETE_OWN_ROWS);
    }

    @AfterEach
    void cleanAfter() {
        jdbcTemplate.update(DELETE_OWN_ROWS);
    }

    @Test
    @WithMockUser(roles = "PHARMACIEN")
    void stubModeLeavesAmountsNullAndEmitsNoEvent() throws Exception {
        PharmacyDispensationRequest request = new PharmacyDispensationRequest(
                "LOT2BILL-DISP-STUB", "LOT2BILL-STUB", INS, "ORD-2026-00001",
                LocalDate.of(2026, 11, 28), "CIP-3400930123456", 2, new BigDecimal("24.50"),
                "PHARMACIE_RABAT_014", "CNSS", "INPE-PH-00881");

        MvcResult result = mockMvc.perform(post("/api/v1/fse/pharmacy")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("Idempotency-Key", "LOT2BILL-KEY-STUB")
                        .header("X-Correlation-ID", "lot2bill-corr-stub")
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statut_fse").value("RECUE"))
                .andExpect(jsonPath("$.statut_liquidation").value("EN_ATTENTE_LIQUIDATION"))
                .andExpect(jsonPath("$.mode").value("STUB"))
                .andExpect(jsonPath("$.idempotent").value(false))
                .andReturn();

        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        assertThat(json.path("base_tnr").isNull()).isTrue();
        assertThat(json.path("taux_amo_applique").isNull()).isTrue();
        assertThat(json.path("part_amo_remboursee").isNull()).isTrue();
        assertThat(json.path("reste_a_charge").isNull()).isTrue();

        Map<String, Object> row = jdbcTemplate.queryForMap(
                "select statut_fse, statut_liquidation, mode from fse_pharmacy where fse_id = ?",
                "LOT2BILL-STUB");
        assertThat(row)
                .containsEntry("statut_fse", "RECUE")
                .containsEntry("statut_liquidation", "EN_ATTENTE_LIQUIDATION")
                .containsEntry("mode", "STUB");

        verify(eventPublisher, never()).publish(any());
    }
}
