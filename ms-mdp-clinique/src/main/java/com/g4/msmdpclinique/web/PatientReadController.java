package com.g4.msmdpclinique.web;

import com.g4.msmdpclinique.entity.Patient;
import com.g4.msmdpclinique.fhir.mapper.PatientMapper;
import com.g4.msmdpclinique.service.PatientReadService;
import com.g4.msmdpclinique.web.dto.fhir.FhirBundle;
import com.g4.msmdpclinique.web.dto.fhir.FhirPatient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** FHIR R4 Patient read endpoints. */
@RestController
public class PatientReadController {

    private final PatientReadService patientReadService;
    private final PatientMapper patientMapper;

    public PatientReadController(PatientReadService patientReadService, PatientMapper patientMapper) {
        this.patientReadService = patientReadService;
        this.patientMapper = patientMapper;
    }

    @GetMapping("/fhir/v1/mdp/Patient")
    public FhirBundle searchByIdentifier(@RequestParam("identifier") String ins) {
        if (ins == null || ins.isBlank()) {
            throw new BadRequestException("Le paramètre identifier est obligatoire.");
        }
        List<FhirPatient> matches = patientReadService.findByIns(ins.trim())
                .map(patientMapper::toFhir)
                .stream()
                .toList();
        return FhirBundle.searchset(matches);
    }

    @GetMapping("/fhir/v1/mdp/Patient/{patientId}")
    public FhirPatient getById(@PathVariable String patientId) {
        Patient patient = patientReadService.getByIdOrIns(patientId);
        return patientMapper.toFhir(patient);
    }
}
