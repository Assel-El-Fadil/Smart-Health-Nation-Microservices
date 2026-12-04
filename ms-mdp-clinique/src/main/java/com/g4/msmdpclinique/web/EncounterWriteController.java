package com.g4.msmdpclinique.web;

import com.g4.msmdpclinique.entity.Consultation;
import com.g4.msmdpclinique.service.AuthenticatedUser;
import com.g4.msmdpclinique.service.EncounterCreationService;
import com.g4.msmdpclinique.web.dto.fhir.FhirEncounter;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;

/** Encounter writes only; reads live in their own controller. */
@RestController
public class EncounterWriteController {

    private final EncounterCreationService encounters;

    public EncounterWriteController(EncounterCreationService encounters) {
        this.encounters = encounters;
    }

    @PostMapping("/fhir/v1/mdp/Encounter")
    public ResponseEntity<FhirEncounter> create(@RequestBody FhirEncounter encounter,
                                                @AuthenticationPrincipal Jwt jwt, HttpServletRequest request) {
        Consultation created = encounters.create(encounter, AuthenticatedUser.from(jwt, request.getRemoteAddr()));
        return ResponseEntity.created(URI.create("/fhir/v1/mdp/Encounter/" + created.id()))
                .body(encounter.asCreated(created.id()));
    }
}
