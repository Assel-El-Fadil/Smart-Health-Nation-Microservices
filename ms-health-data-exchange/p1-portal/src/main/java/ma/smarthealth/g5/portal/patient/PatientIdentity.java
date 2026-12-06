package ma.smarthealth.g5.portal.patient;

public record PatientIdentity(
        String patientReference,
        String patientIns,
        String givenName,
        String familyName,
        String birthDate,
        String gender,
        String currentHospitalId) {
}
