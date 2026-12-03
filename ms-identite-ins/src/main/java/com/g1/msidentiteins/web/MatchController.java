package com.g1.msidentiteins.web;

import com.g1.msidentiteins.entity.Patient;
import com.g1.msidentiteins.match.IdentityMatchService;
import com.g1.msidentiteins.match.MatchCriteria;
import com.g1.msidentiteins.match.MatchDecision;
import com.g1.msidentiteins.web.dto.IppRef;
import com.g1.msidentiteins.web.dto.MatchAmbiguityResponse;
import com.g1.msidentiteins.web.dto.MatchCandidateDto;
import com.g1.msidentiteins.web.dto.MatchRequest;
import com.g1.msidentiteins.web.dto.PatientCardResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * LOT 2 identity matching endpoint. Uses the match service as the single source
 * of decisions; this controller only maps HTTP to/from its decision record.
 * <p>
 * Read-write transaction (not readOnly): a match can lock the candidate patient
 * ({@code SELECT ... FOR UPDATE}) and attach a new IPP, which MySQL rejects inside a
 * read-only transaction. The transaction also keeps the session open while the
 * response maps the lazily loaded IPP list.
 */
@RestController
@RequestMapping("/api/v1/ins")
@Transactional
public class MatchController {

    private final IdentityMatchService identityMatchService;

    public MatchController(IdentityMatchService identityMatchService) {
        this.identityMatchService = identityMatchService;
    }

    @PostMapping("/match")
    public ResponseEntity<?> match(@Valid @RequestBody MatchRequest request) {
        MatchRequest.LocalIppRef local = request.localIdentifier();
        MatchCriteria criteria = new MatchCriteria(
                request.ins(),
                request.cnie(),
                request.nom(),
                request.prenom(),
                request.dateNaissance(),
                request.sexe(),
                local == null ? null : local.establishmentCode(),
                local == null ? null : local.ipp());

        MatchDecision decision = identityMatchService.match(criteria);

        if ("AMBIGU".equals(decision.status()) || "MATCH_AMBIGU".equals(decision.errorCode())) {
            List<MatchCandidateDto> candidates = decision.candidats() == null
                    ? List.of()
                    : decision.candidats().stream()
                            .map(c -> new MatchCandidateDto(c.ins(), c.score(), c.raison()))
                            .toList();
            return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY)
                    .body(new MatchAmbiguityResponse(
                            "MATCH_AMBIGU", "Plusieurs correspondances possibles", candidates));
        }

        String errorCode = decision.errorCode();
        if ("VALIDATION_ERROR".equals(errorCode)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                    "Critères de correspondance insuffisants");
        }
        if ("INS_INTROUVABLE".equals(errorCode)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "INS_INTROUVABLE",
                    "Aucune identité correspondante");
        }
        if ("IPP_CONFLIT".equals(errorCode)) {
            throw new ApiException(HttpStatus.CONFLICT, "IPP_CONFLIT",
                    "IPP déjà rattaché à une autre identité");
        }
        if ("INS_CYCLE".equals(errorCode)) {
            throw new ApiException(HttpStatus.CONFLICT, "INS_CYCLE",
                    "Cycle de fusion détecté");
        }
        if (decision.patient() == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "INS_INTROUVABLE",
                    "Aucune identité correspondante");
        }
        return ResponseEntity.ok(toCardResponse(decision.patient(), decision.status(), decision.score()));
    }

    private PatientCardResponse toCardResponse(Patient p, String matchStatus, Double matchScore) {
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
