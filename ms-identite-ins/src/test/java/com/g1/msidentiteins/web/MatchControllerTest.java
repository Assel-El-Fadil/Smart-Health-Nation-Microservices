package com.g1.msidentiteins.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.g1.msidentiteins.entity.IdentityStatus;
import com.g1.msidentiteins.entity.LocalIdentifier;
import com.g1.msidentiteins.entity.Patient;
import com.g1.msidentiteins.match.IdentityMatchService;
import com.g1.msidentiteins.match.MatchCriteria;
import com.g1.msidentiteins.match.MatchDecision;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class MatchControllerTest {

    @Mock
    private IdentityMatchService identityMatchService;

    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = Jackson2ObjectMapperBuilder.json()
            .featuresToDisable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
            .build();

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new MatchController(identityMatchService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .setMessageConverters(new MappingJackson2HttpMessageConverter(objectMapper))
                .build();
    }

    @Test
    void deterministicMatchReturnsEnrichedFlatCard() throws Exception {
        Patient patient = patient();
        when(identityMatchService.match(any(MatchCriteria.class)))
                .thenReturn(new MatchDecision("MATCH_DETERMINISTE_CNIE", 1.0d, patient, List.of(), null));

        mockMvc.perform(post("/api/v1/ins/match")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestJson()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ins").value("INS-MA-2026-88492014"))
                .andExpect(jsonPath("$.cnie").value("AB123456"))
                .andExpect(jsonPath("$.nom_complet").value("ALAMI Youssef"))
                .andExpect(jsonPath("$.date_naissance").value("1988-04-12"))
                .andExpect(jsonPath("$.statut").value("QUALIFIEE"))
                .andExpect(jsonPath("$.merged_into_ins").value(nullValue()))
                .andExpect(jsonPath("$.organisme_amo").value("CNSS"))
                .andExpect(jsonPath("$.droits_ouverts").value(true))
                .andExpect(jsonPath("$.statut_ald").value(false))
                .andExpect(jsonPath("$.ipps[0].establishment_code").value("CHU_RABAT"))
                .andExpect(jsonPath("$.ipps[0].ipp").value("IPP-104"))
                .andExpect(jsonPath("$.match_status").value("MATCH_DETERMINISTE_CNIE"))
                .andExpect(jsonPath("$.match_score").value(1.0d));

        ArgumentCaptor<MatchCriteria> captor = ArgumentCaptor.forClass(MatchCriteria.class);
        verify(identityMatchService).match(captor.capture());
        assertThat(captor.getValue()).isEqualTo(new MatchCriteria(
                "INS-MA-2026-88492014", "ab123456", "ALAMI", "Youssef",
                LocalDate.of(1988, 4, 12), "M", "CHU_RABAT", "IPP-104"));
    }

    @Test
    void unknownIdentityReturnsJson404() throws Exception {
        when(identityMatchService.match(any(MatchCriteria.class)))
                .thenReturn(new MatchDecision("AUCUN", 0.0d, null, List.of(), "INS_INTROUVABLE"));

        mockMvc.perform(post("/api/v1/ins/match")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestJson()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("INS_INTROUVABLE"))
                .andExpect(jsonPath("$.message").value("Aucune identité correspondante"));
    }

    @Test
    void insufficientCriteriaReturns400() throws Exception {
        when(identityMatchService.match(any(MatchCriteria.class)))
                .thenReturn(new MatchDecision("AUCUN", 0.0d, null, List.of(), "VALIDATION_ERROR"));

        mockMvc.perform(post("/api/v1/ins/match")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.message").value("Critères de correspondance insuffisants"));
    }

    @Test
    void ippConflictReturns409() throws Exception {
        when(identityMatchService.match(any(MatchCriteria.class)))
                .thenReturn(new MatchDecision("AUCUN", 0.0d, null, List.of(), "IPP_CONFLIT"));

        mockMvc.perform(post("/api/v1/ins/match")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestJson()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("IPP_CONFLIT"));
    }

    @Test
    void mergeCycleReturns409() throws Exception {
        when(identityMatchService.match(any(MatchCriteria.class)))
                .thenReturn(new MatchDecision("AUCUN", 0.0d, null, List.of(), "INS_CYCLE"));

        mockMvc.perform(post("/api/v1/ins/match")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestJson()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INS_CYCLE"));
    }

    @Test
    void ambiguityReturns422WithCandidates() throws Exception {
        when(identityMatchService.match(any(MatchCriteria.class)))
                .thenReturn(new MatchDecision("AMBIGU", 0.95d, null, List.of(
                        new MatchDecision.Candidate("INS-MA-2026-88492014", 0.95d, "CNIE_AMBIGU"),
                        new MatchDecision.Candidate("INS-MA-2026-88492099", 0.93d, "CNIE_AMBIGU")),
                        "MATCH_AMBIGU"));

        mockMvc.perform(post("/api/v1/ins/match")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestJson()))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("MATCH_AMBIGU"))
                .andExpect(jsonPath("$.message").value("Plusieurs correspondances possibles"))
                .andExpect(jsonPath("$.match_candidats.length()").value(2))
                .andExpect(jsonPath("$.match_candidats[0].ins").value("INS-MA-2026-88492014"))
                .andExpect(jsonPath("$.match_candidats[0].score").value(0.95d))
                .andExpect(jsonPath("$.match_candidats[0].raison").value("CNIE_AMBIGU"));
    }

    @Test
    void oversizedIdentifierIsRejectedByBeanValidation() throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("ins", "X".repeat(65));
        mockMvc.perform(post("/api/v1/ins/match")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    private String requestJson() throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("ins", "INS-MA-2026-88492014");
        body.put("cnie", "ab123456");
        body.put("nom", "ALAMI");
        body.put("prenom", "Youssef");
        body.put("date_naissance", "1988-04-12");
        body.put("sexe", "M");
        body.put("local_identifier", Map.of("establishment_code", "CHU_RABAT", "ipp", "IPP-104"));
        return objectMapper.writeValueAsString(body);
    }

    private static Patient patient() {
        Patient patient = new Patient();
        patient.setIns("INS-MA-2026-88492014");
        patient.setCnie("AB123456");
        patient.setNom("ALAMI");
        patient.setPrenom("Youssef");
        patient.setDateNaissance(LocalDate.of(1988, 4, 12));
        patient.setSexe("M");
        patient.setStatut(IdentityStatus.QUALIFIEE);
        patient.setOrganismeAmo("CNSS");
        patient.setDroitsOuverts(true);
        patient.setStatutAld(false);
        LocalIdentifier ipp = new LocalIdentifier();
        ipp.setEstablishmentCode("CHU_RABAT");
        ipp.setIpp("IPP-104");
        patient.getLocalIdentifiers().add(ipp);
        return patient;
    }
}
