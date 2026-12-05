package ma.healthnation.pharmacy.shortage.dto;

import java.time.Instant;
import java.util.UUID;
import ma.healthnation.pharmacy.shortage.entity.ShortageAvailability;
import ma.healthnation.pharmacy.shortage.entity.ShortageStatus;

/** Public response fields for an authorized pharmacy user; internal actor and office IDs are omitted. */
public record ShortageReportResponse(
        UUID id,
        String medicationSystem,
        String medicationCode,
        ShortageAvailability availability,
        ShortageStatus status,
        Instant reportedAt,
        Instant resolvedAt) {
}
