package com.g1.msidentiteins.web;

import com.g1.msidentiteins.entity.Patient;
import com.g1.msidentiteins.repository.PatientRepository;
import com.g1.msidentiteins.web.dto.IppRef;
import com.g1.msidentiteins.web.dto.PatientCardResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import java.util.Optional;

/**
 * Patient identity retrieval endpoints (GET /api/v1/ins/{ins} and deterministic match).
 */
@RestController
@RequestMapping("/api/v1/ins")
// Read-only transaction per request: the card includes the lazily loaded IPP list
// (open-in-view is disabled, so without it toCardResponse() throws LazyInitializationException).
@Transactional(readOnly = true)
public class PatientController {

    private final PatientRepository patientRepository;

    public PatientController(PatientRepository patientRepository) {
        this.patientRepository = patientRepository;
    }

    @GetMapping("/{ins}")
    public ResponseEntity<PatientCardResponse> getPatientByIns(@PathVariable String ins) {
        return patientRepository.findByIns(ins)
                .map(this::toCardResponse)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/by-cnie/{cnie}")
    public ResponseEntity<PatientCardResponse> getPatientByCnie(@PathVariable String cnie) {
        return patientRepository.findByCnieIgnoreCase(cnie)
                .map(this::toCardResponse)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/match")
    public ResponseEntity<PatientCardResponse> matchPatient(@RequestBody Map<String, String> body) {
        String cnie = body.get("cnie");
        if (cnie != null && !cnie.isBlank()) {
            Optional<Patient> p = patientRepository.findByCnieIgnoreCase(cnie);
            if (p.isPresent()) {
                return ResponseEntity.ok(toCardResponse(p.get()));
            }
        }
        return ResponseEntity.notFound().build();
    }

    private PatientCardResponse toCardResponse(Patient p) {
        var ipps = p.getLocalIdentifiers().stream()
                .map(li -> new IppRef(li.getEstablishmentCode(), li.getIpp()))
                .toList();

        return new PatientCardResponse(
                p.getIns(),
                p.getCnie(),
                p.getNom(),
                p.getPrenom(),
                p.getNom() + " " + p.getPrenom(),
                p.getDateNaissance(),
                p.getSexe(),
                p.getStatut(),
                p.getMergedIntoIns(),
                p.getOrganismeAmo(),
                p.isDroitsOuverts(),
                p.isStatutAld(),
                ipps,
                "MATCH_DETERMINISTE_CNIE"
        );
    }
}
