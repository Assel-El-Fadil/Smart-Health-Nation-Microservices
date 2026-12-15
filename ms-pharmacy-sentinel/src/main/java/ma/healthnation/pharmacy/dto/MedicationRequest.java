package ma.healthnation.pharmacy.dto;

import java.math.BigDecimal;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

public record MedicationRequest(
        @NotBlank @Size(max = 255) String system,
        @NotBlank @Size(max = 128) String code,
        @NotBlank @Size(max = 160) String internationalNonproprietaryName,
        @NotBlank @Size(max = 160) String brandName,
        @NotBlank @Size(max = 80) String strength,
        @NotBlank @Size(max = 80) String pharmaceuticalForm,
        @Size(max = 32) String atcCode,
        @NotBlank @Size(max = 64) String dispensingUnit,
        @NotBlank @Size(max = 120) String productClass,
        @NotNull Boolean ordonnanceRequise,
        @Size(max = 32) String g1ProductCode,
        @PositiveOrZero @Digits(integer = 10, fraction = 2) BigDecimal unitPriceMad) {
    @JsonIgnore
    @AssertTrue(message = "Renseignez ensemble le code produit G1 et le prix unitaire en MAD.")
    public boolean isBillingComplete() {
        return (g1ProductCode != null && !g1ProductCode.isBlank()) == (unitPriceMad != null);
    }
}
