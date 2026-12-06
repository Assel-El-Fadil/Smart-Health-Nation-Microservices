package com.g4.msmdpclinique;

import com.g4.msmdpclinique.entity.AuditEvent;
import com.g4.msmdpclinique.entity.Consultation;
import com.g4.msmdpclinique.entity.Patient;
import com.g4.msmdpclinique.integration.minio.MinioStorageService;
import com.g4.msmdpclinique.repository.AuditEventRepository;
import com.g4.msmdpclinique.repository.ConsultationRepository;
import com.g4.msmdpclinique.repository.PatientRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.data.mongodb.core.MongoOperations;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.MongoDBContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Phase 3 full FHIR read catalog, $everything, AuditEvent forensic search, and MinIO streaming. */
@SpringBootTest(properties = {
        "mdp.minio.access-key=test",
        "mdp.minio.secret-key=test",
        "eureka.client.enabled=false"
})
@AutoConfigureMockMvc
@Testcontainers
class Phase3ReadIntegrationTest {

    @Container
    @ServiceConnection
    static final MongoDBContainer MONGO = new MongoDBContainer("mongo:7");

    @Autowired MockMvc mvc;
    @Autowired MongoOperations mongo;
    @Autowired PatientRepository patients;
    @Autowired ConsultationRepository consultations;
    @Autowired AuditEventRepository audits;

    @MockitoBean
    MinioStorageService minioStorage;

    @BeforeEach
    void reset() {
        consultations.deleteAll();
        patients.deleteAll();
        audits.deleteAll();
        mongo.remove(new org.springframework.data.mongodb.core.query.Query(), "counters");

        patients.insert(new Patient(
                "pat-001", "INS-0000000001", "L123456", true, "Alaoui", "Salma", "F",
                LocalDate.of(1990, 5, 14), "12 rue des Orangers", "Tétouan", "+212600000000",
                "salma.alaoui@example.ma",
                new Patient.Insurance("CNSS", "CNSS-987654321", "actif", LocalDate.of(2015, 3, 1), null, null),
                List.of(new Patient.Allergy("all-pat001-01", "Pénicilline", "allergy", "high", "active",
                        "Urticaire", "moderate", LocalDate.of(2024, 7, 15))),
                List.of(new Patient.PatientCondition("cond-pat001-01", "I10", "Hypertension artérielle",
                        "active", LocalDate.of(2024, 3, 1))),
                new Patient.ResearchConsent(true, Instant.parse("2026-10-02T17:14:00Z"), "patient")));

        consultations.insert(new Consultation(
                "cons-042", "pat-001", "finished", "AMB", "Consultation de médecine générale",
                "Contrôle de la tension artérielle",
                Instant.parse("2026-11-20T08:00:00Z"), Instant.parse("2026-11-20T08:25:00Z"),
                new Consultation.Doctor("INPE000000001", "Bennani", "Youssef", "Médecine générale"),
                new Consultation.Organization("CHU-TET-01", "CHU Mohammed VI — Tétouan", "hospital"),
                List.of(
                        new Consultation.Observation("obs-cons042-01", "8867-4", "Heart rate", "vital-signs",
                                72, "/min", Instant.parse("2026-11-20T08:05:00Z")),
                        new Consultation.Observation("obs-cons042-02", "2339-0", "Glucose", "laboratory",
                                95, "mg/dL", Instant.parse("2026-11-20T08:10:00Z"))),
                List.of(new Consultation.Diagnosis("I10", "Hypertension artérielle", 1)),
                List.of(new Consultation.Procedure("proc-cons042-01", "18557009", "Suture",
                        Instant.parse("2026-11-20T08:15:00Z"), "2 points")),
                List.of(
                        new Consultation.Prescription("pres-108", "Amlodipine 5 mg", "C08CA01", "1/jour",
                                30.0, "comprimé", null, 2, LocalDate.of(2026, 11, 20), LocalDate.of(2027, 2, 20), "active",
                                List.of(new Consultation.Dispensation("disp-pres108-01",
                                        new Consultation.Pharmacien("INPE000087654", "Idrissi"),
                                        new Consultation.Pharmacie("PHARM-TET-012", "Pharmacie Al Andalous"),
                                        Instant.parse("2026-11-21T10:30:00Z"), 30.0, 30, "completed"))),
                        new Consultation.Prescription("pres-109", "Paracétamol 1 g", "N02BE01", "si besoin",
                                10.0, "comprimé", null, 0, LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 15), "completed",
                                List.of())),
                new Consultation.CompteRendu("Compte rendu de consultation", "final", "11488-4",
                        List.of(new Consultation.Section("Conclusion", null, "Tension stable.")),
                        new Consultation.Validator("INPE000000001", "Bennani"),
                        Instant.parse("2026-11-20T08:30:00Z"), "manual"),
                List.of(new Consultation.AttachedDocument("doc-cons042-01", "lab_report", "pdf",
                        "patient-pat-001/consult-cons-042/bilan.pdf",
                        Instant.parse("2026-11-20T13:00:00Z"), "CHU-TET-01", "Bilan sanguin"))));
    }

    @Test
    void everythingAssemblesAllClinicalResourcesForSalma() throws Exception {
        mvc.perform(get("/fhir/v1/mdp/Patient/INS-0000000001/$everything").with(userToken("PATIENT")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resourceType").value("Bundle"))
                .andExpect(jsonPath("$.type").value("collection"))
                .andExpect(jsonPath("$.entry.length()").value(16))
                .andExpect(jsonPath("$.entry[?(@.resource.resourceType=='Patient')].resource.identifier[0].system")
                        .value("urn:ma:ins"))
                .andExpect(jsonPath("$.entry[?(@.resource.id=='CHU-TET-01')].resource.identifier[0].system")
                        .value("urn:ma:etablissement"))
                .andExpect(jsonPath("$.entry[?(@.resource.id=='PHARM-TET-012')].resource.resourceType")
                        .value("Organization"))
                .andExpect(jsonPath("$.entry[?(@.resource.id=='cond-pat001-01')].resource.category[0].coding[0].code")
                        .value("problem-list-item"))
                .andExpect(jsonPath("$.entry[?(@.resource.id=='dx-cons042-01')].resource.category[0].coding[0].code")
                        .value("encounter-diagnosis"))
                .andExpect(jsonPath("$.entry[?(@.resource.id=='dx-cons042-01')].resource.encounter.reference")
                        .value("Encounter/cons-042"))
                .andExpect(jsonPath("$.entry[?(@.resource.resourceType=='AllergyIntolerance')]").exists())
                .andExpect(jsonPath("$.entry[?(@.resource.resourceType=='Encounter')]").exists())
                .andExpect(jsonPath("$.entry[?(@.resource.id=='obs-cons042-01')].resource.code.coding[0].system")
                        .value("http://loinc.org"))
                .andExpect(jsonPath("$.entry[?(@.resource.resourceType=='Procedure')].resource.code.coding[0].system")
                        .value("http://snomed.info/sct"))
                .andExpect(jsonPath("$.entry[?(@.resource.id=='pres-108')].resource.medicationCodeableConcept.coding[0].system")
                        .value("http://www.whocc.no/atc"))
                .andExpect(jsonPath("$.entry[?(@.resource.resourceType=='MedicationDispense')]").exists())
                .andExpect(jsonPath("$.entry[?(@.resource.id=='diag-cons042')]").exists())
                .andExpect(jsonPath("$.entry[?(@.resource.id=='comp-cons042')].resource.type.coding[0].system")
                        .value("http://loinc.org"))
                .andExpect(jsonPath("$.entry[?(@.resource.id=='doc-cons042-01')]").exists());

        assertThat(audits.findAll()).singleElement().satisfies(event -> {
            assertThat(event.action()).isEqualTo("R");
            assertThat(event.entity().patientId()).isEqualTo("pat-001");
        });
    }

    @Test
    void supportsFilteredClinicalGetsAndPractitionerSearch() throws Exception {
        mvc.perform(get("/fhir/v1/mdp/Observation")
                        .param("patient", "pat-001")
                        .param("category", "laboratory")
                        .param("code", "2339-0")
                        .with(userToken("MEDECIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.entry[0].resource.id").value("obs-cons042-02"));

        mvc.perform(get("/fhir/v1/mdp/Condition").param("patient", "pat-001").with(userToken("MEDECIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(2));

        mvc.perform(get("/fhir/v1/mdp/AllergyIntolerance").param("patient", "pat-001").with(userToken("PHARMACIEN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1));

        mvc.perform(get("/fhir/v1/mdp/MedicationRequest")
                        .param("patient", "INS-0000000001")
                        .param("status", "active")
                        .with(userToken("PHARMACIEN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.entry[0].resource.id").value("pres-108"));

        mvc.perform(get("/fhir/v1/mdp/MedicationDispense").param("patient", "pat-001").with(userToken("PATIENT")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.entry[0].resource.daysSupply.unit").value("jours"))
                .andExpect(jsonPath("$.entry[0].resource.daysSupply.value").value(30.0))
                .andExpect(jsonPath("$.entry[0].resource.medicationCodeableConcept.coding[0].system")
                        .value("http://www.whocc.no/atc"))
                .andExpect(jsonPath("$.entry[0].resource.medicationCodeableConcept.coding[0].code").value("C08CA01"))
                .andExpect(jsonPath("$.entry[0].resource.medicationCodeableConcept.text").value("Amlodipine 5 mg"));

        mvc.perform(get("/fhir/v1/mdp/DiagnosticReport").param("patient", "pat-001").with(userToken("MEDECIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.entry[0].resource.id").value("diag-cons042"));

        mvc.perform(get("/fhir/v1/mdp/DocumentReference")
                        .param("patient", "pat-001")
                        .param("type", "lab_report")
                        .with(userToken("MEDECIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.entry[0].resource.content[0].attachment.url")
                        .value("/fhir/v1/mdp/files/patient-pat-001/consult-cons-042/bilan.pdf"));

        mvc.perform(get("/fhir/v1/mdp/Composition").param("patient", "pat-001").with(userToken("MEDECIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.entry[0].resource.id").value("comp-cons042"));

        mvc.perform(get("/fhir/v1/mdp/Encounter").param("practitioner", "INPE000000001").with(userToken("MEDECIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.entry[0].resource.id").value("cons-042"));
    }

    @Test
    void searchesAuditEventsByAgentAndDateRange() throws Exception {
        audits.insert(new AuditEvent("aud-100", "R", Instant.parse("2026-11-15T10:00:00Z"), "0",
                new AuditEvent.Agent("human", "42", "INPE000000001", "MEDECIN", "10.0.0.1", "CHU_TETOUAN"),
                new AuditEvent.EntityRef("Patient", "pat-001", "pat-001"), "patient.read", "consultation"));
        audits.insert(new AuditEvent("aud-101", "R", Instant.parse("2026-12-01T10:00:00Z"), "4",
                new AuditEvent.Agent("human", "42", "INPE000000001", "MEDECIN", "10.0.0.1", "CHU_TETOUAN"),
                new AuditEvent.EntityRef("Patient", "pat-001", "pat-001"), "patient.read", "denied"));
        audits.insert(new AuditEvent("aud-102", "R", Instant.parse("2026-11-20T10:00:00Z"), "0",
                new AuditEvent.Agent("human", "99", null, "PHARMACIEN", "10.0.0.2", null),
                new AuditEvent.EntityRef("Patient", "pat-001", "pat-001"), "prescriptions.active", "dispensation"));

        mvc.perform(get("/fhir/v1/mdp/AuditEvent")
                        .param("agent", "42")
                        .param("date", "ge2026-11-01")
                        .param("date", "le2026-12-31")
                        .param("_count", "1")
                        .with(userToken("ANALYSTE_CERT")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(2))
                .andExpect(jsonPath("$.link[0].relation").value("next"))
                .andExpect(jsonPath("$.entry.length()").value(1))
                .andExpect(jsonPath("$.entry[0].resource.id").value("aud-101"))
                .andExpect(jsonPath("$.entry[0].resource.agent[0].who.identifier.value").value("42"))
                .andExpect(jsonPath("$.entry[0].resource.source.site").value("CHU_TETOUAN"))
                .andExpect(jsonPath("$.entry[0].resource.agent[0].network.address").value("10.0.0.1"))
                .andExpect(jsonPath("$.entry[0].resource.entity[0].what.reference").value("Patient/pat-001"));
    }

    @Test
    void streamsFilesWithMatrixCheckAndAuditsBothSuccessAndRefusal() throws Exception {
        String key = "patient-pat-001/consult-cons-042/bilan.pdf";
        when(minioStorage.open(key)).thenReturn(new MinioStorageService.StoredFile(
                new ByteArrayInputStream("PDF-BYTES".getBytes(StandardCharsets.UTF_8)), "application/pdf"));

        mvc.perform(get("/fhir/v1/mdp/files/" + key).with(userToken("MEDECIN")))
                .andExpect(status().isOk())
                .andExpect(content().contentType("application/pdf"))
                .andExpect(content().string("PDF-BYTES"));

        mvc.perform(get("/fhir/v1/mdp/files/" + key).with(userToken("RECEPTIONNISTE")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        assertThat(audits.findAll()).hasSize(2);
        assertThat(audits.findAll().get(0).outcome()).isEqualTo("0");
        assertThat(audits.findAll().get(1).outcome()).isEqualTo("4");
    }

    /** The doctor treats Salma (cons-042) and the patient is Salma: reads are limited to that. */
    private static JwtRequestPostProcessor userToken(String role) {
        return jwt().jwt(token -> {
            token.subject("user-42").claim("uid", 42L).claim("roles", List.of(role));
            if ("MEDECIN".equals(role)) {
                token.claim("inpe", "INPE000000001");
            }
            if ("PATIENT".equals(role)) {
                token.claim("ins", "INS-0000000001");
            }
        });
    }
}
