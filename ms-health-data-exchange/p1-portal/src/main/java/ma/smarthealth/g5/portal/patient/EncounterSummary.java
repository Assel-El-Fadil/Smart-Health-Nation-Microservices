package ma.smarthealth.g5.portal.patient;

public record EncounterSummary(
        String encounterId,
        String status,
        String type,
        String start,
        String end,
        String hospitalId,
        String practitioner,
        String reason) {
}
