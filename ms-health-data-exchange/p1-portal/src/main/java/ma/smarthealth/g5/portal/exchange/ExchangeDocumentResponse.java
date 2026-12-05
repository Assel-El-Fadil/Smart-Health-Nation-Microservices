package ma.smarthealth.g5.portal.exchange;

import java.time.Instant;

public record ExchangeDocumentResponse(
        String documentId,
        String category,
        String sourceHospitalId,
        String description,
        Instant issuedAt,
        String contentUrl) {
}
