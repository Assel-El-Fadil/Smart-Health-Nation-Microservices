package ma.smarthealth.g5.portal.patient;

public record PatientSearchResult(
        String patientReference,
        String patientIns,
        String givenName,
        String familyName) {
}
