package ma.smarthealth.g5.discharge.service;

import ma.smarthealth.g5.discharge.client.G4DpiClient;
import ma.smarthealth.g5.discharge.domain.DischargeEvent;
import ma.smarthealth.g5.discharge.domain.DischargeInvoice;
import ma.smarthealth.g5.discharge.domain.DischargeStatus;
import ma.smarthealth.g5.discharge.domain.DischargeStep;
import ma.smarthealth.g5.discharge.domain.DischargeWorkflow;
import ma.smarthealth.g5.discharge.dto.DepartureConfirmationResponse;
import ma.smarthealth.g5.discharge.dto.DischargeDetailsDto;
import ma.smarthealth.g5.discharge.dto.DischargeDossierUpdatedEvent;
import ma.smarthealth.g5.discharge.dto.DischargeEventDto;
import ma.smarthealth.g5.discharge.dto.DischargeStepDto;
import ma.smarthealth.g5.discharge.dto.DischargeSummaryDto;
import ma.smarthealth.g5.discharge.dto.EncounterSummaryDto;
import ma.smarthealth.g5.discharge.dto.InvoiceResponseDto;
import ma.smarthealth.g5.discharge.dto.PatientSummaryDto;
import ma.smarthealth.g5.discharge.exception.ApiException;
import ma.smarthealth.g5.discharge.repository.DischargeEventRepository;
import ma.smarthealth.g5.discharge.repository.DischargeInvoiceRepository;
import ma.smarthealth.g5.discharge.repository.DischargeStepRepository;
import ma.smarthealth.g5.discharge.repository.DischargeWorkflowRepository;
import ma.smarthealth.g5.discharge.security.ReceptionistContext;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
public class DischargeReceptionService {

    private final DischargeWorkflowRepository workflowRepository;
    private final DischargeStepRepository stepRepository;
    private final DischargeEventRepository eventRepository;
    private final DischargeInvoiceRepository invoiceRepository;
    private final InvoiceGenerationService invoiceGenerationService;
    private final KafkaEventPreviewService kafkaEventPreviewService;
    private final G4DpiClient g4DpiClient;

    public DischargeReceptionService(
        DischargeWorkflowRepository workflowRepository,
        DischargeStepRepository stepRepository,
        DischargeEventRepository eventRepository,
        DischargeInvoiceRepository invoiceRepository,
        InvoiceGenerationService invoiceGenerationService,
        KafkaEventPreviewService kafkaEventPreviewService,
        G4DpiClient g4DpiClient
    ) {
        this.workflowRepository = workflowRepository;
        this.stepRepository = stepRepository;
        this.eventRepository = eventRepository;
        this.invoiceRepository = invoiceRepository;
        this.invoiceGenerationService = invoiceGenerationService;
        this.kafkaEventPreviewService = kafkaEventPreviewService;
        this.g4DpiClient = g4DpiClient;
    }

    @Transactional(readOnly = true)
    public List<DischargeSummaryDto> listDischarges(ReceptionistContext ctx, DischargeStatus status) {
        List<DischargeWorkflow> workflows = status != null
            ? workflowRepository.findByHospitalIdAndStatusOrderByUpdatedAtDesc(ctx.activeHospitalId(), status)
            : workflowRepository.findByHospitalIdOrderByUpdatedAtDesc(ctx.activeHospitalId());
        return workflows.stream().map(this::toSummaryDto).toList();
    }

    @Transactional(readOnly = true)
    public DischargeDetailsDto getDetails(Long dischargeId, ReceptionistContext ctx) {
        DischargeWorkflow workflow = loadAuthorizedWorkflow(dischargeId, ctx);

        PatientSummaryDto patient = g4DpiClient.findPatientByIns(workflow.getPatientIns()).orElse(null);
        EncounterSummaryDto encounter = g4DpiClient.findEncounterById(workflow.getEncounterId()).orElse(null);

        List<DischargeStepDto> steps = stepRepository.findByDischargeIdOrderByIdAsc(dischargeId).stream()
            .map(this::toStepDto)
            .toList();

        DischargeInvoice invoice = invoiceRepository.findByDischargeId(dischargeId).orElse(null);
        InvoiceResponseDto invoiceDto = invoice != null ? invoiceGenerationService.toDto(invoice) : null;

        List<DischargeEventDto> events = eventRepository.findByDischargeIdOrderByCreatedAtDesc(dischargeId).stream()
            .map(this::toEventDto)
            .toList();

        DischargeDossierUpdatedEvent kafkaPreview = kafkaEventPreviewService.buildPreview(workflow, invoice);

        return new DischargeDetailsDto(
            toSummaryDto(workflow),
            patient,
            encounter,
            steps,
            invoiceDto,
            events,
            kafkaPreview
        );
    }

    @Transactional
    public DepartureConfirmationResponse confirmDeparture(Long dischargeId, ReceptionistContext ctx) {
        DischargeWorkflow workflow = loadAuthorizedWorkflow(dischargeId, ctx);

        if (workflow.getStatus() == DischargeStatus.COMPLETED) {
            throw new ApiException(HttpStatus.CONFLICT, "ALREADY_COMPLETED", "Le départ a déjà été confirmé.");
        }

        if (workflow.getStatus() != DischargeStatus.WAITING_DEPARTURE
            && workflow.getStatus() != DischargeStatus.WAITING_G4_SYNC) {
            throw new ApiException(
                HttpStatus.UNPROCESSABLE_ENTITY,
                "INVALID_STATUS_FOR_DEPARTURE",
                "Le dossier doit être au statut WAITING_DEPARTURE ou WAITING_G4_SYNC pour confirmer le départ."
            );
        }
        if (workflow.getMedicalValidatedAt() == null) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "MEDICAL_VALIDATION_MISSING", "La validation médicale est requise avant le départ.");
        }

        if (workflow.getDepartureConfirmedAt() == null) {
            workflow.setDepartureConfirmedAt(Instant.now());
            workflow.setConfirmedBy(ctx.uid());
            saveEvent(workflow, "DEPARTURE_CONFIRMATION_REQUESTED", ctx.uid(), "Confirmation administrative du départ");
        }

        boolean g4Closed = g4DpiClient.closeEncounter(workflow.getEncounterId());
        if (g4Closed) {
            workflow.setStatus(DischargeStatus.COMPLETED);
            saveEvent(workflow, "DEPARTURE_CONFIRMED", ctx.uid(), "Départ confirmé et séjour clôturé dans G4");
        } else {
            workflow.setStatus(DischargeStatus.WAITING_G4_SYNC);
            saveEvent(workflow, "G4_DEPARTURE_SYNC_FAILED", ctx.uid(), "Clôture G4 non confirmée; dossier en attente de synchronisation");
        }

        DischargeWorkflow saved = workflowRepository.save(workflow);
        DischargeInvoice invoice = invoiceRepository.findByDischargeId(dischargeId).orElse(null);
        DischargeDossierUpdatedEvent kafkaPreview = kafkaEventPreviewService.buildPreview(saved, invoice);

        String message = g4Closed
            ? "Départ confirmé et dossier finalisé (COMPLETED)."
            : "Départ enregistré localement; en attente de confirmation de clôture G4 (WAITING_G4_SYNC).";

        return new DepartureConfirmationResponse(
            saved.getId(),
            saved.getStatus(),
            saved.getDepartureConfirmedAt(),
            saved.getConfirmedBy(),
            g4Closed,
            message,
            kafkaPreview
        );
    }

    private DischargeWorkflow loadAuthorizedWorkflow(Long dischargeId, ReceptionistContext ctx) {
        DischargeWorkflow workflow = workflowRepository.findById(dischargeId)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "DISCHARGE_NOT_FOUND", "Dossier de sortie introuvable."));
        if (!ctx.canAccessHospital(workflow.getHospitalId())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "HOSPITAL_FORBIDDEN", "Accès interdit pour cet établissement.");
        }
        return workflow;
    }

    private void saveEvent(DischargeWorkflow workflow, String type, String actorId, String details) {
        DischargeEvent event = new DischargeEvent();
        event.setDischarge(workflow);
        event.setEventType(type);
        event.setActorId(actorId);
        event.setDetails(details);
        eventRepository.save(event);
    }

    private DischargeSummaryDto toSummaryDto(DischargeWorkflow w) {
        return new DischargeSummaryDto(
            w.getId(),
            w.getPatientIns(),
            w.getEncounterId(),
            w.getDoctorInpe(),
            w.getHospitalId(),
            w.getStatus(),
            w.getMedicalValidatedAt(),
            w.getInvoiceId(),
            w.getInvoiceStatus() == ma.smarthealth.g5.discharge.domain.InvoiceStatus.CREATED ? "GENERATED" : w.getInvoiceStatus().name(),
            w.getDepartureConfirmedAt(),
            w.getConfirmedBy(),
            w.getUpdatedAt()
        );
    }

    private DischargeStepDto toStepDto(DischargeStep s) {
        return new DischargeStepDto(s.getId(), s.getStepType(), s.getStatus(), s.getCompletedAt(), s.getCompletedBy());
    }

    private DischargeEventDto toEventDto(DischargeEvent e) {
        return new DischargeEventDto(e.getId(), e.getEventType(), e.getActorId(), e.getDetails(), e.getCreatedAt());
    }
}
