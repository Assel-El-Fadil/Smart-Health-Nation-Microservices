package ma.smarthealth.g5.portal.patient;

import java.util.List;

public record PatientClinicalSummary(
        List<String> allergies,
        List<String> chronicConditions,
        EncounterSummary lastEncounter,
        EncounterSummary activeEncounter,
        List<ClinicalItem> observations,
        List<ClinicalItem> procedures,
        List<ClinicalItem> medicationRequests,
        List<ClinicalItem> diagnosticReports,
        List<ClinicalItem> documents) {
}
