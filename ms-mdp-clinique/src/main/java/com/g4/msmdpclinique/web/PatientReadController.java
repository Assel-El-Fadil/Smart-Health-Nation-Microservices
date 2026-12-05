package com.g4.msmdpclinique.web;

import com.g4.msmdpclinique.entity.AuditEvent;
import com.g4.msmdpclinique.entity.Patient;
import com.g4.msmdpclinique.fhir.mapper.PatientMapper;
import com.g4.msmdpclinique.service.AuditEventService;
import com.g4.msmdpclinique.service.AuthenticatedUser;
import com.g4.msmdpclinique.service.EverythingService;
import com.g4.msmdpclinique.service.PatientReadService;
import com.g4.msmdpclinique.web.dto.fhir.FhirBundle;
import com.g4.msmdpclinique.web.dto.fhir.FhirPatient;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Optional;

/** FHIR R4 Patient read endpoints with minimal dossier-level read logging (conventions.md §4). */
@RestController
public class PatientReadController {

    private final PatientReadService patientReadService;
    private final PatientMapper patientMapper;
    private final EverythingService everythingService;
    private final AuditEventService audit;

    public PatientReadController(PatientReadService patientReadService,
                                 PatientMapper patientMapper,
                                 EverythingService everythingService,
                                 AuditEventService audit) {
        this.patientReadService = patientReadService;
        this.patientMapper = patientMapper;
        this.everythingService = everythingService;
        this.audit = audit;
    }

    @GetMapping("/fhir/v1/mdp/Patient")
    public FhirBundle searchByIdentifier(@RequestParam("identifier") String ins,
                                         @AuthenticationPrincipal Jwt jwt,
                                         HttpServletRequest request) {
        if (ins == null || ins.isBlank()) {
            throw new BadRequestException("Le paramètre identifier est obligatoire.");
        }
        Optional<Patient> found = patientReadService.findByIns(ins.trim());
        found.ifPresent(p -> logDossierRead(p.id(), jwt, request, "patient_search"));
        List<FhirPatient> matches = found.map(patientMapper::toFhir).stream().toList();
        return FhirBundle.searchset(matches);
    }

    @GetMapping("/fhir/v1/mdp/Patient/{patientId}")
    public FhirPatient getById(@PathVariable String patientId,
                               @AuthenticationPrincipal Jwt jwt,
                               HttpServletRequest request) {
        Patient patient = patientReadService.getByIdOrIns(patientId);
        logDossierRead(patient.id(), jwt, request, "patient_read");
        return patientMapper.toFhir(patient);
    }

    @GetMapping("/fhir/v1/mdp/Patient/{patientId}/$everything")
    public FhirBundle everything(@PathVariable String patientId,
                                 @AuthenticationPrincipal Jwt jwt,
                                 HttpServletRequest request) {
        FhirBundle bundle = everythingService.assemble(patientId);
        Patient patient = patientReadService.getByIdOrIns(patientId);
        logDossierRead(patient.id(), jwt, request, "everything_read");
        return bundle;
    }

    private void logDossierRead(String patientId, Jwt jwt, HttpServletRequest request, String reason) {
        if (jwt == null) {
            return;
        }
        AuthenticatedUser caller = AuthenticatedUser.from(jwt, request.getRemoteAddr());
        audit.record(AuditEventService.ACTION_READ, AuditEventService.OUTCOME_SUCCESS, caller,
                caller.firstRole(), new AuditEvent.EntityRef("Patient", patientId, patientId),
                "patient.read", reason);
    }
}
