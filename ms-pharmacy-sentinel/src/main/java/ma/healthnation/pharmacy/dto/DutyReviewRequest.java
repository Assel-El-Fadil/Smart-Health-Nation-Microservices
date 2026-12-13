package ma.healthnation.pharmacy.dto;

import jakarta.validation.constraints.Size;

public record DutyReviewRequest(@Size(max = 500) String note) {
}
