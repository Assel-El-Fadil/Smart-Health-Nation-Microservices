package ma.smarthealth.g5.portal.exchange;

import java.time.Instant;

public record SharedDocument(
        String documentReference,
        String storageKey,
        String category,
        String sourceHospitalId,
        String encounterId,
        String description,
        Instant issuedAt) {
}
