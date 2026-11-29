package com.g1.msidentiteins.web;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.g1.msidentiteins.entity.IdentityStatus;
import com.g1.msidentiteins.entity.LocalIdentifier;
import com.g1.msidentiteins.entity.Patient;
import com.g1.msidentiteins.repository.PatientRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class PatientControllerLot2Test {

    @Mock
    private PatientRepository patientRepository;

    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = Jackson2ObjectMapperBuilder.json()
            .featuresToDisable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
            .build();

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new PatientController(patientRepository))
                .setControllerAdvice(new GlobalExceptionHandler())
                .setMessageConverters(new MappingJackson2HttpMessageConverter(objectMapper))
                .build();
    }

    @Test
    void getByInsReturnsFlatCardWithResolutionStatus() throws Exception {
        Patient patient = patient("INS-MA-2026-88492014", "AB123456", IdentityStatus.QUALIFIEE, null);
        addIpp(patient, "CHU_RABAT", "IPP-104");
        addIpp(patient, "CHU_CASA", "IPP-872");
        when(patientRepository.findByIns("INS-MA-2026-88492014")).thenReturn(Optional.of(patient));

        mockMvc.perform(get("/api/v1/ins/ins-ma-2026-88492014"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ins").value("INS-MA-2026-88492014"))
                .andExpect(jsonPath("$.nom_complet").value("ALAMI Youssef"))
                .andExpect(jsonPath("$.date_naissance").value("1988-04-12"))
                .andExpect(jsonPath("$.ipps.length()").value(2))
                .andExpect(jsonPath("$.ipps[1].establishment_code").value("CHU_CASA"))
                .andExpect(jsonPath("$.match_status").value("RESOLUTION_INS"));
    }

    @Test
    void invalidInsReturns400WithBody() throws Exception {
        mockMvc.perform(get("/api/v1/ins/bad!ins"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INS_INVALIDE"));
        verifyNoInteractions(patientRepository);
    }

    @Test
    void unknownInsReturns404WithBody() throws Exception {
        when(patientRepository.findByIns("INS-MA-2026-00000000")).thenReturn(Optional.empty());

        mockMvc.perform(get("/api/v1/ins/INS-MA-2026-00000000"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("INS_INTROUVABLE"))
                .andExpect(jsonPath("$.message").value("Aucune identité correspondante"));
    }

    @Test
    void duplicateCnieReturns409() throws Exception {
        when(patientRepository.findAllByCnieIgnoreCase("AB123456")).thenReturn(List.of(
                patient("INS-MA-2026-88492014", "AB123456", IdentityStatus.QUALIFIEE, null),
                patient("INS-MA-2026-88492099", "AB123456", IdentityStatus.PROVISOIRE, null)));

        mockMvc.perform(get("/api/v1/ins/by-cnie/AB123456"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CNIE_AMBIGU"));
    }

    @Test
    void uniqueCnieReturnsCard() throws Exception {
        Patient patient = patient("INS-MA-2026-88492014", "AB123456", IdentityStatus.QUALIFIEE, null);
        when(patientRepository.findAllByCnieIgnoreCase("ab123456")).thenReturn(List.of(patient));

        mockMvc.perform(get("/api/v1/ins/by-cnie/ab123456"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ins").value("INS-MA-2026-88492014"))
                .andExpect(jsonPath("$.match_status").value("RESOLUTION_INS"));
    }

    @Test
    void mergedInsResolvesToTarget() throws Exception {
        Patient old = patient("INS-OLD-01", "AB123456", IdentityStatus.FUSIONNEE, "INS-NEW-01");
        Patient target = patient("INS-NEW-01", "AB123456", IdentityStatus.QUALIFIEE, null);
        when(patientRepository.findByIns("INS-OLD-01")).thenReturn(Optional.of(old));
        when(patientRepository.findByIns("INS-NEW-01")).thenReturn(Optional.of(target));

        MvcResult result = mockMvc.perform(get("/api/v1/ins/INS-OLD-01"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ins").value("INS-NEW-01"))
                .andExpect(jsonPath("$.merged_into_ins").value(nullValue()))
                .andExpect(jsonPath("$.match_status").value("RESOLUTION_INS"))
                .andReturn();

        JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
        assertThat(body.get("statut").asText()).isEqualTo("QUALIFIEE");
    }

    @Test
    void mergeCycleReturns409() throws Exception {
        Patient a = patient("INS-A-0001", "AB123456", IdentityStatus.FUSIONNEE, "INS-B-0001");
        Patient b = patient("INS-B-0001", "AB123456", IdentityStatus.FUSIONNEE, "INS-A-0001");
        when(patientRepository.findByIns("INS-A-0001")).thenReturn(Optional.of(a));
        when(patientRepository.findByIns("INS-B-0001")).thenReturn(Optional.of(b));

        mockMvc.perform(get("/api/v1/ins/INS-A-0001"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INS_CYCLE"))
                .andExpect(jsonPath("$.message").value("Cycle de fusion détecté"));
    }

    private static Patient patient(String ins, String cnie, IdentityStatus status, String mergedInto) {
        Patient patient = new Patient();
        patient.setIns(ins);
        patient.setCnie(cnie);
        patient.setNom("ALAMI");
        patient.setPrenom("Youssef");
        patient.setDateNaissance(LocalDate.of(1988, 4, 12));
        patient.setSexe("M");
        patient.setStatut(status);
        patient.setMergedIntoIns(mergedInto);
        patient.setOrganismeAmo("CNSS");
        patient.setDroitsOuverts(true);
        return patient;
    }

    private static void addIpp(Patient patient, String establishmentCode, String ipp) {
        LocalIdentifier localIdentifier = new LocalIdentifier();
        localIdentifier.setEstablishmentCode(establishmentCode);
        localIdentifier.setIpp(ipp);
        patient.getLocalIdentifiers().add(localIdentifier);
    }
}
