package com.g3.msrecherche.controller;

import com.g3.msrecherche.service.CohorteService;
import com.g3.msrecherche.dto.CohortStatsResponse;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Responsable : Personne 3.
 * Endpoints prévus :
 *   GET /api/v1/recherche/projects/{id}/cohort/stats  statistiques de la cohorte
 */
@RestController
@RequestMapping("/api/v1/recherche/projects")
@PreAuthorize("hasRole('CHERCHEUR')")
public class CohorteController {

    private final CohorteService service;

    public CohorteController(CohorteService service) {
        this.service = service;
    }

    @GetMapping("/{id}/cohort/stats")
    public CohortStatsResponse statistiques(@PathVariable Long id, Authentication authentication) {
        return service.statistiquesCohorte(id, authentication);
    }
}
