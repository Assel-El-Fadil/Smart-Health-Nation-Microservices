package ma.healthnation.pharmacy.dto;

import java.time.Instant;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import ma.healthnation.pharmacy.entity.DutyType;

public record DutyProposalRequest(
        @NotNull Instant startsAt,
        @NotNull Instant endsAt,
        @NotNull DutyType dutyType,
        @Size(max = 500) String note) {
}
