package ma.smarthealth.g5.portal.patient;

public record ClinicalItem(
        String id,
        String type,
        String display,
        String effectiveAt,
        String status,
        String value,
        String unit,
        String reference) {
}
