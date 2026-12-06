package com.g3.msrecherche.controller;

import com.g3.msrecherche.service.ComiteService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Responsable : Personne 2.
 * Endpoints prévus :
 *   GET   /api/v1/recherche/comite/demandes        liste des demandes à examiner
 *   GET   /api/v1/recherche/comite/demandes/{id}   détails d'une demande
 *   PATCH /api/v1/recherche/projects/{id}/decision enregistrer la décision du comité
 */
@RestController
@RequestMapping("/api/v1/recherche")
@PreAuthorize("hasRole('COMITE_RECHERCHE')")
public class ComiteController {

    private final ComiteService service;

    public ComiteController(ComiteService service) {
        this.service = service;
    }
}
