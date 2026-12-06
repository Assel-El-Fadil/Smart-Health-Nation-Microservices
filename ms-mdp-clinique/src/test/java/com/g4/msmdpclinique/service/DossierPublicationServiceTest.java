package com.g4.msmdpclinique.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.g4.msmdpclinique.entity.Patient;
import com.g4.msmdpclinique.integration.kafka.TopicAProducer;
import com.g4.msmdpclinique.repository.PatientRepository;
import com.g4.msmdpclinique.web.dto.fhir.FhirBundle;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** Who gets a dossier published on Topic A, under which key, and that a failure never reaches the writer. */
class DossierPublicationServiceTest {

    private final PatientRepository patients = mock(PatientRepository.class);
    private final EverythingService everything = mock(EverythingService.class);
    private final TopicAProducer topicA = mock(TopicAProducer.class);
    private final ObjectMapper json = new ObjectMapper();
    private DossierPublicationService service;

    @BeforeEach
    void wire() {
        service = new DossierPublicationService(patients, everything, json, topicA);
        when(everything.assembleForResearch("pat-001")).thenReturn(
                FhirBundle.collection(List.of(Map.of("resourceType", "Patient", "id", "pat-001"))));
    }

    @Test
    void aConsentedPatientsWholeDossierIsSentUnderTheirIns() throws Exception {
        when(patients.findById("pat-001")).thenReturn(Optional.of(patient("INS-001", true)));

        service.publishIfConsented("pat-001");

        ArgumentCaptor<String> value = ArgumentCaptor.forClass(String.class);
        verify(topicA).send(eq("INS-001"), value.capture());
        JsonNode bundle = json.readTree(value.getValue());
        assertThat(bundle.get("resourceType").asText()).isEqualTo("Bundle");
        assertThat(bundle.get("type").asText()).isEqualTo("collection");
        assertThat(bundle.get("entry").get(0).get("resource").get("id").asText()).isEqualTo("pat-001");
        // Topic A carries the minimal Patient (no CIN/contact/address), never the full $everything one.
        verify(everything, never()).assemble(any());
    }

    @Test
    void withoutConsentNothingIsAssembledNorSent() {
        when(patients.findById("pat-001")).thenReturn(Optional.of(patient("INS-001", false)));

        service.publishIfConsented("pat-001");

        verifyNoInteractions(everything, topicA);
    }

    @Test
    void aPatientWhoNeverAnsweredIsNotPublished() {
        when(patients.findById("pat-001")).thenReturn(Optional.of(patient("INS-001", null)));

        service.publishIfConsented("pat-001");

        verifyNoInteractions(everything, topicA);
    }

    @Test
    void anUnknownPatientIsNotPublished() {
        when(patients.findById("pat-001")).thenReturn(Optional.empty());

        service.publishIfConsented("pat-001");

        verifyNoInteractions(everything, topicA);
    }

    @Test
    void aPatientWithoutAnInsIsKeyedByTheirId() {
        when(patients.findById("pat-001")).thenReturn(Optional.of(patient(null, true)));

        service.publishIfConsented("pat-001");

        verify(topicA).send(eq("pat-001"), any());
    }

    @Test
    void aFailureIsSwallowedSoTheWriteThatCalledItIsNeverUndone() {
        when(patients.findById("pat-001")).thenReturn(Optional.of(patient("INS-001", true)));
        when(everything.assembleForResearch("pat-001")).thenThrow(new IllegalStateException("MongoDB is away"));

        assertThatCode(() -> service.publishIfConsented("pat-001")).doesNotThrowAnyException();
        verify(topicA, never()).send(any(), any());

        doReturn(FhirBundle.collection(List.of())).when(everything).assembleForResearch("pat-001");
        doThrow(new IllegalStateException("broker is away")).when(topicA).send(any(), any());
        assertThatCode(() -> service.publishIfConsented("pat-001")).doesNotThrowAnyException();
    }

    private static Patient patient(String ins, Boolean consent) {
        return new Patient("pat-001", ins, null, true, "Alaoui", "Salma", "female", null, null, null, null, null,
                null, List.of(), List.of(),
                consent == null ? null : new Patient.ResearchConsent(consent, Instant.EPOCH, "pat-001"));
    }
}
