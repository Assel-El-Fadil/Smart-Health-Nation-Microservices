package com.g1.msidentiteins.web;

import com.g1.msidentiteins.entity.IdentityStatus;
import com.g1.msidentiteins.entity.Patient;
import com.g1.msidentiteins.repository.PatientRepository;
import com.g1.msidentiteins.web.dto.IppRef;
import com.g1.msidentiteins.web.dto.PatientCardResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Patient identity retrieval endpoints (GET /api/v1/ins/{ins} and /by-cnie/{cnie}).
 */
@RestController
@RequestMapping("/api/v1/ins")
// Read-only transaction per request: the card includes the lazily loaded IPP list
// (open-in-view is disabled, so without it toCardResponse() throws LazyInitializationException).
@Transactional(readOnly = true)
public class PatientController {

    private static final Pattern INS_PATTERN = Pattern.compile("^[A-Z0-9-]{8,64}$");
    private static final int MAX_MERGE_HOPS = 3;

    private final PatientRepository patientRepository;

    public PatientController(PatientRepository patientRepository) {
        this.patientRepository = patientRepository;
    }

    @GetMapping("/{ins}")
    public ResponseEntity<PatientCardResponse> getPatientByIns(@PathVariable String ins) {
        String normalizedIns = normalizeIns(ins);
        Patient patient = patientRepository.findByIns(normalizedIns)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "INS_INTROUVABLE",
                        "Aucune identité correspondante"));
        return ResponseEntity.ok(toCardResponse(resolveMerged(patient), "RESOLUTION_INS", null));
    }

    @GetMapping("/by-cnie/{cnie}")
    public ResponseEntity<PatientCardResponse> getPatientByCnie(@PathVariable String cnie) {
        List<Patient> patients = patientRepository.findAllByCnieIgnoreCase(cnie.trim());
        if (patients.isEmpty()) {
            throw new ApiException(HttpStatus.NOT_FOUND, "INS_INTROUVABLE",
                    "Aucune identité correspondante");
        }
        if (patients.size() > 1) {
            throw new ApiException(HttpStatus.CONFLICT, "CNIE_AMBIGU",
                    "Plusieurs identités partagent ce CNIE");
        }
        return ResponseEntity.ok(toCardResponse(patients.get(0), "RESOLUTION_INS", null));
    }

    private String normalizeIns(String ins) {
        String normalized = ins == null ? null : ins.trim().toUpperCase(Locale.ROOT);
        if (normalized == null || !INS_PATTERN.matcher(normalized).matches()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INS_INVALIDE", "Format INS invalide");
        }
        return normalized;
    }

    private Patient resolveMerged(Patient patient) {
        Patient current = patient;
        Set<String> seen = new HashSet<>();
        seen.add(current.getIns().toUpperCase(Locale.ROOT));

        for (int hop = 0; hop < MAX_MERGE_HOPS; hop++) {
            if (current.getStatut() != IdentityStatus.FUSIONNEE || current.getMergedIntoIns() == null
                    || current.getMergedIntoIns().isBlank()) {
                return current;
            }
            String nextIns = current.getMergedIntoIns().trim().toUpperCase(Locale.ROOT);
            if (!seen.add(nextIns)) {
                throw new ApiException(HttpStatus.CONFLICT, "INS_CYCLE", "Cycle de fusion détecté");
            }
            Optional<Patient> next = patientRepository.findByIns(nextIns);
            if (next.isEmpty()) {
                throw new ApiException(HttpStatus.NOT_FOUND, "INS_INTROUVABLE",
                        "Aucune identité correspondante");
            }
            current = next.get();
        }
        if (current.getStatut() == IdentityStatus.FUSIONNEE && current.getMergedIntoIns() != null
                && !current.getMergedIntoIns().isBlank()) {
            throw new ApiException(HttpStatus.CONFLICT, "INS_CYCLE", "Cycle de fusion détecté");
        }
        return current;
    }

    PatientCardResponse toCardResponse(Patient p, String matchStatus, Double matchScore) {
        List<IppRef> ipps = p.getLocalIdentifiers().stream()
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
                matchStatus,
                matchScore);
    }
}
