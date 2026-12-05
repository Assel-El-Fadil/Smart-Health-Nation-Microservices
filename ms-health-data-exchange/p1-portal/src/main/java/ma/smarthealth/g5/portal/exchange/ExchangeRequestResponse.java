package ma.smarthealth.g5.portal.exchange;

import java.time.Instant;

public record ExchangeRequestResponse(
        String requestId,
        String patientIns,
        String patientReference,
        String encounterId,
        String requestingUserId,
        String requestingDoctorId,
        String sourceHospitalId,
        String targetHospitalId,
        String documentCategory,
        String reason,
        ExchangeRequestStatus status,
        Instant createdAt,
        Instant updatedAt) {

    public static ExchangeRequestResponse from(ExchangeRequest request) {
        return new ExchangeRequestResponse(
                request.requestReference(),
                request.patientIns(),
                request.patientReference(),
                request.encounterId(),
                request.requestingUserId().equals(request.requestingDoctorId())
                        ? null : request.requestingUserId(),
                request.requestingDoctorId(),
                request.sourceHospitalId(),
                request.targetHospitalId(),
                request.documentCategory(),
                request.reason(),
                request.status(),
                request.createdAt(),
                request.updatedAt());
    }
}
