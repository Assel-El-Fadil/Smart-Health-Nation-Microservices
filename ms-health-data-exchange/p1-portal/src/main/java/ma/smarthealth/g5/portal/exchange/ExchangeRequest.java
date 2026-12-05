package ma.smarthealth.g5.portal.exchange;

import java.time.Instant;

public record ExchangeRequest(
        long id,
        String requestReference,
        String patientIns,
        String patientReference,
        String encounterId,
        String requestingUserId,
        String requestingDoctorId,
        String sourceHospitalId,
        String targetHospitalId,
        String documentCategory,
        String documentReference,
        String reason,
        ExchangeRequestStatus status,
        Instant createdAt,
        Instant updatedAt) {
}
