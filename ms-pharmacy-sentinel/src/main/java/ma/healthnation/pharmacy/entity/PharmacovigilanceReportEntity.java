package ma.healthnation.pharmacy.entity;

import java.time.Instant;
import java.util.UUID;

/** Candidate protected adverse-reaction report; intentionally contains no direct patient identifier. */
public record PharmacovigilanceReportEntity(
        UUID id,
        String medicationSystem,
        String medicationCode,
        String reporterUid,
        String pharmacyCode,
        Instant reactionOccurredAt,
        String reactionDescription,
        String seriousness,
        String status,
        Instant reportedAt) {
}
