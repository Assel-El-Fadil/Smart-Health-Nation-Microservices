package ma.healthnation.pharmacy.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record PublicPharmacyCreateRequest(
        @NotNull @Valid PharmacyDto pharmacy,
        @NotNull @Positive Long pharmacistUid) {
}
