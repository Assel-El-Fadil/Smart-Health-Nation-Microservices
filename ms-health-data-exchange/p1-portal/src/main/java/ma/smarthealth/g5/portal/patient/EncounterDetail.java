package ma.smarthealth.g5.portal.patient;

import java.util.List;

public record EncounterDetail(
        EncounterSummary encounter,
        List<ClinicalItem> observations,
        List<ClinicalItem> conditions,
        List<ClinicalItem> procedures,
        List<ClinicalItem> medicationRequests,
        List<ClinicalItem> diagnosticReports,
        List<ClinicalItem> documents) {
}
