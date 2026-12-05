package ma.smarthealth.g5.discharge.dto;

import ma.smarthealth.g5.discharge.domain.InvoiceStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record InvoiceResponseDto(
    Long id,
    String invoiceNumber,
    Long dischargeId,
    String patientIns,
    String encounterId,
    String hospitalId,
    String currency,
    BigDecimal totalAmount,
    InvoiceStatus status,
    Instant issuedAt,
    String issuedBy,
    List<InvoiceLineDto> lines
) {}
