package ma.healthnation.pharmacy.dispensation;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.List;
import java.util.UUID;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

final class DispensationContracts {
    private DispensationContracts() {}

    record Identify(@NotBlank @Size(max = 16) String cnie) {}
    record Eligibility(UUID contextId, String organismeAmo, boolean droitsOuverts) {}
    record Confirm(@NotNull UUID dispensationId, @NotNull UUID contextId,
                   @NotBlank @Size(max = 128) String prescriptionRef,
                   @NotEmpty @Size(max = 50) List<@NotNull @Valid SelectedLine> lines) {}
    record SelectedLine(@NotBlank @Size(max = 128) String lineRef, @Positive int quantity) {}
    record Prescription(String prescriptionRef, List<PrescriptionLine> lines) {}
    record PrescriptionLine(String lineRef, String medicationCode, String name, String dosage,
                            java.math.BigDecimal prescribedQuantity, String unit) {}
    record DpiPrescription(Prescription view, String subject, JsonNode medication, String quantityCode) {}
    record DispensedLine(String prescriptionLineRef, String medicationCode, int quantityDispensed, String unit) {}
    record Status(UUID dispensationId, String dpi, String facturation) {}
}