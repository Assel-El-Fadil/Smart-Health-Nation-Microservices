package ma.smarthealth.g5.discharge.dto.request;
/** Provisional draft; clinical completeness is checked by future business logic. */
public record DischargeReportRequest(String admissionReason, String mainDiagnosis,
        String associatedDiagnoses, String hospitalizationSummary, String examinations,
        String treatments, String clinicalEvolution, String dischargeCondition) {}

