package ma.smarthealth.g5.discharge.dto;

import java.util.List;

public record DischargeDetailsDto(
    DischargeSummaryDto workflow,
    PatientSummaryDto patient,
    EncounterSummaryDto encounter,
    List<DischargeStepDto> medicalSteps,
    InvoiceResponseDto invoice,
    List<DischargeEventDto> events,
    DischargeDossierUpdatedEvent kafkaEventPreview
) {}
