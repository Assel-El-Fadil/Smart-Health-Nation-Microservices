package com.g3.msrecherche.controller;

import com.g3.msrecherche.service.ExtractionService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Responsable : Personne 3.
 * Endpoints prévus :
 *   GET /api/v1/recherche/projects/{id}/extract  extraction autorisée
 */
@RestController
@RequestMapping("/api/v1/recherche/projects")
@PreAuthorize("hasRole('CHERCHEUR')")
public class ExtractionController {

    private final ExtractionService service;

    public ExtractionController(ExtractionService service) {
        this.service = service;
    }
}
