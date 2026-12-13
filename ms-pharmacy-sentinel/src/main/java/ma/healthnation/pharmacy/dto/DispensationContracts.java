package ma.healthnation.pharmacy.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.databind.JsonNode;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

public final class DispensationContracts {
    private DispensationContracts() {}

    public record Identify(@NotBlank @Size(max = 16) String cnie) {}
    public record Eligibility(UUID contextId, String organismeAmo, boolean droitsOuverts) {}
    public record Confirm(@NotNull UUID dispensationId, @NotNull UUID contextId,
                   @NotBlank @Size(max = 128) String prescriptionRef,
                   @NotEmpty @Size(max = 1) List<@NotNull @Valid SelectedLine> lines) {}
    // Omit the optional quote to preserve the request hash for pre-existing clients.
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record SelectedLine(@NotBlank @Size(max = 128) String lineRef, @Positive int quantity,
                               @NotNull UUID medicationId, @Positive int daysSupply,
                               @Valid ExpectedBilling expectedBilling) {}
    public record ExpectedBilling(@NotBlank @Size(max = 32) String g1ProductCode,
                                  @NotNull @PositiveOrZero @Digits(integer = 10, fraction = 2) BigDecimal unitPriceMad) {}
    public record Prescription(String prescriptionRef, List<PrescriptionLine> lines) {}
    public record PrescriptionLine(String lineRef, String medicationCode, String name, String dosage,
                            BigDecimal prescribedQuantity, String unit) {}
    public record DpiPrescription(Prescription view, String subject, JsonNode medication, String quantityCode) {}
    public record Status(UUID dispensationId, String dpi, String facturation, String publication) {}
}
