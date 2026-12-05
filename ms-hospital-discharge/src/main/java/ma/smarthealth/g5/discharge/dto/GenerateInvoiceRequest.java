package ma.smarthealth.g5.discharge.dto;

import jakarta.validation.Valid;
import java.util.List;

public record GenerateInvoiceRequest(
    @Valid List<BillableItemDto> additionalItems
) {}
