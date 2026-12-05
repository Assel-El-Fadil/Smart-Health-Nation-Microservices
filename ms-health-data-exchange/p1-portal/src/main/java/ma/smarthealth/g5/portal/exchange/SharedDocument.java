package ma.smarthealth.g5.portal.exchange;

import java.time.Instant;

public record SharedDocument(
        String documentReference,
        String category,
        String sourceHospitalId,
        String description,
        Instant issuedAt) {
}
