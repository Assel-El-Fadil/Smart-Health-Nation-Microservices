package ma.smarthealth.g5.portal.client;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import ma.smarthealth.g5.portal.patient.ClinicalItem;
import ma.smarthealth.g5.portal.patient.EncounterDetail;
import ma.smarthealth.g5.portal.patient.EncounterSummary;
import ma.smarthealth.g5.portal.patient.PatientClinicalSummary;
import ma.smarthealth.g5.portal.patient.PatientIdentity;
import ma.smarthealth.g5.portal.security.UserContext;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

@Component
@ConditionalOnProperty(name = "app.g4.mode", havingValue = "mock", matchIfMissing = true)
public class MockG4DpiFhirClient implements G4DpiFhirClient {
    private LocalEncounterCatalog localCatalog;
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    public void setLocalCatalog(LocalEncounterCatalog localCatalog) { this.localCatalog = localCatalog; }
    private static final String RABAT = "HOSPITAL-RABAT";
    private static final PatientIdentity PATIENT_1 = new PatientIdentity(
            "patient-fhir-demo-1001", "INS-DEMO-001", "Amine", "Exemple",
            "1985-04-12", "male", RABAT);
    private static final PatientIdentity PATIENT_2 = new PatientIdentity(
            "patient-fhir-demo-1002", "INS-DEMO-002", "Nadia", "Fictive",
            "1978-09-23", "female", RABAT);
    private static final EncounterSummary ENCOUNTER_1 = new EncounterSummary(
            "encounter-fhir-demo-501", "in-progress", "Hospitalisation",
            "2026-12-03T08:30:00Z", null, RABAT, "Dr Amine Démo", "Suivi de démonstration");
    private static final EncounterSummary ENCOUNTER_2 = new EncounterSummary(
            "encounter-fhir-demo-499", "finished", "Consultation",
            "2026-10-10T10:00:00Z", "2026-10-10T10:35:00Z", RABAT,
            "Dr Amine Démo", "Consultation de démonstration");
    private static final EncounterSummary ENCOUNTER_3 = new EncounterSummary(
            "encounter-fhir-demo-498", "finished", "Consultation",
            "2026-09-18T09:00:00Z", "2026-09-18T09:25:00Z", RABAT,
            "Dr Amine Démo", "Consultation de démonstration");
    private static final List<ClinicalItem> OBSERVATIONS = List.of(
            new ClinicalItem("obs-demo-1", "Observation", "Tension arterielle", "2026-12-03T09:00:00Z",
                    "final", "120/80", "mmHg", "encounter-fhir-demo-501"),
            new ClinicalItem("obs-demo-2", "Observation", "Temperature", "2026-12-03T09:05:00Z",
                    "final", "36.8", "°C", "encounter-fhir-demo-501"));
    private static final List<ClinicalItem> CONDITIONS = List.of(
            new ClinicalItem("condition-demo-1", "Condition", "Antecedent fictif", "2024-01-01",
                    "active", null, null, null));
    private static final List<ClinicalItem> MEDICATIONS = List.of(
            new ClinicalItem("medication-request-demo-1", "MedicationRequest",
                    "Traitement de demonstration", "2026-12-03", "active", "1", "prise/jour", null));
    private static final List<ClinicalItem> PROCEDURES = List.of(
            new ClinicalItem("procedure-demo-1", "Procedure", "Acte de demonstration",
                    "2026-12-03T10:00:00Z", "completed", null, null, "encounter-fhir-demo-501"));
    private static final List<ClinicalItem> REPORTS = List.of(
            new ClinicalItem("report-demo-1", "DiagnosticReport", "Resultat de demonstration",
                    "2026-12-03T11:00:00Z", "final", null, null, null));
    private static final List<ClinicalItem> DOCUMENTS = List.of(
            new ClinicalItem("document-reference-demo-1", "DocumentReference",
                    "Compte rendu fictif (metadonnees uniquement)", "2026-12-03T11:30:00Z",
                    "current", null, null, "document-reference-demo-1"));

    private final Map<String, PatientIdentity> patients = Map.of(
            PATIENT_1.patientReference(), PATIENT_1,
            PATIENT_2.patientReference(), PATIENT_2);

    @Override
    public List<PatientIdentity> findPatientsByIns(String ins, UserContext user) {
        return patients.values().stream()
                .filter(patient -> patient.patientIns().equalsIgnoreCase(ins))
                .filter(patient -> canAccess(patient, user))
                .toList();
    }

    @Override
    public Optional<PatientIdentity> getPatientByIns(String ins, UserContext user) {
        PatientIdentity patient = patients.values().stream()
                .filter(value -> value.patientIns().equalsIgnoreCase(ins))
                .findFirst()
                .orElse(null);
        if (patient == null) {
            return Optional.empty();
        }
        verifyAccess(patient, user);
        return Optional.of(patient);
    }

    private Optional<PatientIdentity> getPatient(String patientReference, UserContext user) {
        PatientIdentity patient = patients.get(patientReference);
        if (patient == null) {
            return Optional.empty();
        }
        verifyAccess(patient, user);
        return Optional.of(patient);
    }

    @Override
    public List<EncounterSummary> getEncountersByIns(String ins, UserContext user) {
        PatientIdentity patient = getPatientByIns(ins, user).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Patient not found"));
        if (localCatalog != null && user.roles().contains("MEDECIN")) return localCatalog.encounters(ins, user);
        return PATIENT_1.patientReference().equals(patient.patientReference())
                ? List.of(ENCOUNTER_1, ENCOUNTER_2)
                : List.of(ENCOUNTER_3);
    }

    @Override
    public PatientClinicalSummary getClinicalSummaryByIns(String ins, UserContext user) {
        PatientIdentity patient = getPatientByIns(ins, user).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Patient not found"));
        boolean isFirstPatient = PATIENT_1.patientReference().equals(patient.patientReference());
        List<EncounterSummary> shared = localCatalog != null && user.roles().contains("MEDECIN")
                ? localCatalog.encounters(ins, user) : null;
        EncounterSummary active = shared == null ? (isFirstPatient ? ENCOUNTER_1 : null)
                : shared.stream().filter(e -> "in-progress".equals(e.status()))
                        .max(java.util.Comparator.comparing(e -> e.start() == null ? "" : e.start())).orElse(null);
        EncounterSummary last = shared == null ? (isFirstPatient ? ENCOUNTER_2 : ENCOUNTER_3)
                : shared.stream().filter(e -> "finished".equals(e.status()))
                        .max(java.util.Comparator.comparing(e -> e.start() == null ? "" : e.start())).orElse(null);
        return new PatientClinicalSummary(
                List.of("Aucune allergie declaree dans ce jeu fictif"),
                List.of("Antecedent fictif"),
                last, active,
                OBSERVATIONS, PROCEDURES, MEDICATIONS, REPORTS, DOCUMENTS);
    }

    @Override
    public Optional<EncounterDetail> getEncounter(
            String encounterId, String patientIns, String patientReference, UserContext user) {
        PatientIdentity patient = getPatient(patientReference, user).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Patient not found"));
        if (!patient.patientIns().equalsIgnoreCase(patientIns))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Patient reference does not match INS");
        EncounterSummary encounter = getEncountersByIns(patientIns, user).stream()
                .filter(item -> item.encounterId().equals(encounterId))
                .findFirst()
                .orElse(null);
        if (encounter == null) {
            return Optional.empty();
        }
        if (!List.of(ENCOUNTER_1.encounterId(), ENCOUNTER_2.encounterId(), ENCOUNTER_3.encounterId()).contains(encounterId))
            return Optional.of(new EncounterDetail(encounter, List.of(), List.of(), List.of(), List.of(), List.of(), List.of()));
        return Optional.of(new EncounterDetail(encounter, OBSERVATIONS, CONDITIONS,
                PROCEDURES, MEDICATIONS, REPORTS, DOCUMENTS));
    }

    private boolean canAccess(PatientIdentity patient, UserContext user) {
        return user.activeHospitalId().equals(patient.currentHospitalId());
    }

    private void verifyAccess(PatientIdentity patient, UserContext user) {
        if (!canAccess(patient, user)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "The mock G4 adapter has no access grant for this patient at the selected hospital");
        }
    }
}
