package ma.smarthealth.g5.discharge.dto;

import ma.smarthealth.g5.discharge.domain.DischargeStatus;
import ma.smarthealth.g5.discharge.domain.InvoiceStatus;

import java.time.Instant;

public record DischargeSummaryDto(
    Long id,
    String patientIns,
    String encounterId,
    String doctorInpe,
    String hospitalId,
    DischargeStatus status,
    Instant medicalValidatedAt,
    String invoiceId,
    InvoiceStatus invoiceStatus,
    Instant departureConfirmedAt,
    String confirmedBy,
    Instant updatedAt
) {}
