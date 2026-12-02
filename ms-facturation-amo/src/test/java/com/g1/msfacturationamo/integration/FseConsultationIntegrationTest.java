package com.g1.msfacturationamo.integration;

import com.g1.msfacturationamo.outbox.OutboxEventRepository;
import com.g1.msfacturationamo.outbox.OutboxFseValidatedEventPublisher;
import com.g1.msfacturationamo.support.TestPostgres;
import com.g1.msfacturationamo.web.dto.FseValidatedEvent;
import com.g1.msfacturationamo.web.dto.InsEligibility;
import com.g1.msfacturationamo.web.dto.LiquidationCommand;
import com.g1.msfacturationamo.web.dto.LiquidationResult;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "eureka.client.enabled=false")
@AutoConfigureMockMvc
@ActiveProfiles("dev")
@EnabledIf(value = "com.g1.msfacturationamo.support.TestPostgres#available", disabledReason = TestPostgres.DISABLED_REASON)
class FseConsultationIntegrationTest {

    private static final String URL = "/api/v1/fse/consultation";
    private static final String INS = "INS-MA-2026-88492014";
    private static final String FSE = "FSE-IT-CONSULTATION-1";
    private static final String CONSULTATION = "CONSULTATION-IT-1";
    private static final LiquidationResult LIQUIDATION = new LiquidationResult(
            "EN_COURS_ANALYSE_IA", new BigDecimal("150.00"), new BigDecimal("0.70"),
            new BigDecimal("105.00"), new BigDecimal("145.00"), "LIQ-IT-CONSULTATION");
    private static final String PAYLOAD = """
            {
              "consultation_id":"CONSULTATION-IT-1", "fse_id":"FSE-IT-CONSULTATION-1",
              "ins":"ins-ma-2026-88492014", "encounter_id":"ENCOUNTER-IT-1",
              "date_consultation":"2026-11-19", "code_ngap":"cs-150",
              "montant_facture":250.0, "inpe_praticien":"045123789"
            }
            """;

    @Autowired
    private MockMvc mvc;
    @Autowired
    private JdbcTemplate jdbc;
    @MockitoBean
    private IdentityInsClient identity;
    @MockitoBean
    private ConsentCheckPort consent;
    @MockitoBean
    private LiquidationPort liquidation;
    @MockitoSpyBean
    private OutboxFseValidatedEventPublisher publisher;

    @DynamicPropertySource
    static void postgres(DynamicPropertyRegistry registry) {
        TestPostgres.register(registry);
    }

    @BeforeEach
    void prepare() {
        when(identity.verify(INS)).thenReturn(new InsEligibility(INS, "QUALIFIEE", true, "CNSS", false));
        when(consent.careAllowed(INS)).thenReturn(true);
        when(liquidation.liquidate(any())).thenReturn(LIQUIDATION);
    }

    @AfterEach
    void clean() {
        jdbc.update("delete from outbox_event where aggregate_id = ?", FSE);
        jdbc.update("delete from fse_consultation where fse_id = ?", FSE);
    }

    @Test
    void publieUneSeuleFseValideeEtRejoueLeMemeContenu() throws Exception {
        submit(PAYLOAD, CONSULTATION)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.statut_fse").value("VALIDEE"))
                .andExpect(jsonPath("$.part_amo_remboursee").value(105.0))
                .andExpect(jsonPath("$.reste_a_charge").value(145.0))
                .andExpect(jsonPath("$.replayed").value(false));
        mvc.perform(post(URL).with(jwt()).contentType(MediaType.APPLICATION_JSON)
                        .content(PAYLOAD.replace("250.0", "250.00").replace("cs-150", "CS-150")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.replayed").value(true));
        submit(PAYLOAD.replace("250.0", "251.0"), CONSULTATION)
                .andExpect(status().isConflict());
        submit(PAYLOAD, "autre-cle").andExpect(status().isConflict());

        verify(identity).verify(INS);
        verify(liquidation).liquidate(new LiquidationCommand(
                INS, false, "CNSS", "CS-150", 1, new BigDecimal("250.00"), LocalDate.of(2026, 11, 19)));
        assertThat(jdbc.queryForObject("""
                select count(*) from outbox_event
                where aggregate_id = ? and aggregate_type = 'FseConsultation'
                  and event_type = 'fse.validee' and payload ->> 'type_fse' = 'CONSULTATION'
                  and payload ->> 'dispensation_id' = ? and payload ->> 'inpe' = '045123789'
                """, Integer.class, FSE, CONSULTATION)).isEqualTo(1);
    }

    @Test
    void unRejeuConcurrentNeRelancePasLaLiquidation() throws Exception {
        CountDownLatch processing = new CountDownLatch(1);
        CountDownLatch finish = new CountDownLatch(1);
        when(liquidation.liquidate(any())).thenAnswer(invocation -> {
            processing.countDown();
            assertThat(finish.await(10, TimeUnit.SECONDS)).isTrue();
            return LIQUIDATION;
        });

        try (var worker = Executors.newSingleThreadExecutor()) {
            var first = worker.submit(() -> submit(PAYLOAD, CONSULTATION).andExpect(status().isCreated()));
            try {
                assertThat(processing.await(10, TimeUnit.SECONDS)).isTrue();
                submit(PAYLOAD, CONSULTATION)
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.replayed").value(true));
            } finally {
                finish.countDown();
            }
            first.get(10, TimeUnit.SECONDS);
        }
        verify(liquidation).liquidate(any());
        assertThat(outboxCount()).isEqualTo(1);
    }

    @Test
    void refuseUneRequeteSansJwtOuAvecUnInpeInvalide() throws Exception {
        mvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(PAYLOAD))
                .andExpect(status().isUnauthorized());
        submit(PAYLOAD.replace("045123789", "INVALIDE"), CONSULTATION)
                .andExpect(status().isBadRequest());
        verifyNoInteractions(identity, liquidation);
    }

    @Test
    void conserveLeRejetPourConsentementRefuseSansPublier() throws Exception {
        when(consent.careAllowed(INS)).thenReturn(false);
        submit(PAYLOAD, CONSULTATION)
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("CONSENTEMENT_REFUSE"));
        assertThat(jdbc.queryForObject("select error_code from fse_consultation where fse_id = ?",
                String.class, FSE)).isEqualTo("CONSENTEMENT_REFUSE");
        verifyNoInteractions(liquidation);
        assertThat(outboxCount()).isZero();
    }

    @Test
    void annuleLaFinalisationEtLInsertionOutboxSiLaPublicationEchoue() throws Exception {
        doAnswer(invocation -> {
            invocation.callRealMethod();
            throw new IllegalStateException("Panne simulée après l’insertion outbox.");
        }).when(publisher).publish(any(FseValidatedEvent.class));

        submit(PAYLOAD, CONSULTATION).andExpect(status().isInternalServerError());
        assertThat(outboxCount()).isZero();
        assertThat(jdbc.queryForObject("select statut_fse from fse_consultation where fse_id = ?",
                String.class, FSE)).isEqualTo("REJETEE");
        assertThat(jdbc.queryForObject("select part_amo_remboursee from fse_consultation where fse_id = ?",
                BigDecimal.class, FSE)).isNull();
    }

    private ResultActions submit(String payload, String key) throws Exception {
        return mvc.perform(post(URL).with(jwt()).contentType(MediaType.APPLICATION_JSON)
                .header("Idempotency-Key", key).content(payload));
    }

    private int outboxCount() {
        return jdbc.queryForObject("select count(*) from outbox_event where aggregate_id = ?", Integer.class, FSE);
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class OutboxConfiguration {
        @Bean
        @Primary
        OutboxFseValidatedEventPublisher consultationOutboxPublisher(
                OutboxEventRepository repository, ObjectMapper mapper) {
            return new OutboxFseValidatedEventPublisher(repository, mapper);
        }
    }
}
