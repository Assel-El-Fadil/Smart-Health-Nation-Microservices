package com.g4.msmdpclinique.web;

import com.g4.msmdpclinique.entity.Patient;
import com.g4.msmdpclinique.service.AuthenticatedUser;
import com.g4.msmdpclinique.service.ResearchConsentService;
import com.g4.msmdpclinique.web.dto.ResearchConsentRequest;
import com.g4.msmdpclinique.web.dto.ResearchConsentResponse;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** The patient portal's consent toggle. Non-FHIR, under our gateway route (conventions.md §5). */
@RestController
public class ResearchConsentController {

    private final ResearchConsentService service;

    public ResearchConsentController(ResearchConsentService service) {
        this.service = service;
    }

    @PutMapping(value = "/fhir/v1/mdp/patient/{ins}/research-consent",
            consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Donner ou retirer le consentement à la recherche",
            description = "Rôle PATIENT, sur son propre dossier uniquement (claim ins égale à {ins}).")
    public ResearchConsentResponse update(@PathVariable String ins, @RequestBody ResearchConsentRequest body,
                                          @AuthenticationPrincipal Jwt jwt, HttpServletRequest request) {
        // A real JSON boolean only: "true" or 1 must not be read as a consent.
        if (!(body.granted() instanceof Boolean granted)) {
            throw new BadRequestException("granted est obligatoire et doit valoir true ou false.");
        }
        Patient.ResearchConsent consent = service.update(ins, granted,
                AuthenticatedUser.from(jwt, request.getRemoteAddr()));
        return new ResearchConsentResponse(ins, consent.granted(), consent.updatedAt(), consent.updatedBy());
    }
}
