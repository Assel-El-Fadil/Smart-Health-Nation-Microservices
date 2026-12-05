package com.g3.msrecherche.controller;

import com.g3.msrecherche.service.ProjetService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Responsable : Personne 1.
 * Endpoints prévus :
 *   POST /api/v1/recherche/projects          déposer un projet
 *   GET  /api/v1/recherche/projects          mes projets
 *   GET  /api/v1/recherche/projects/{id}     détails / suivi
 */
@RestController
@RequestMapping("/api/v1/recherche/projects")
@PreAuthorize("hasRole('CHERCHEUR')")
public class ProjetController {

    private final ProjetService service;

    public ProjetController(ProjetService service) {
        this.service = service;
    }
}
