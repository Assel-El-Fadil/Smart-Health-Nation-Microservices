package ma.smarthealth.g5.discharge.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record BillableItemDto(
    @NotBlank String itemCode,
    @NotBlank String label,
    @NotBlank String category,
    @Min(1) int quantity,
    @NotNull BigDecimal unitPrice
) {}
