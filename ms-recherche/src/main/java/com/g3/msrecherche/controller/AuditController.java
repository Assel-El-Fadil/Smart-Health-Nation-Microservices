package com.g3.msrecherche.controller;

import com.g3.msrecherche.service.AuditService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Responsable : Personne 3.
 * Endpoints prévus :
 *   GET /api/v1/recherche/audit  consulter le journal d'audit (permissions à confirmer)
 */
@RestController
@RequestMapping("/api/v1/recherche/audit")
@PreAuthorize("hasAnyRole('COMITE_RECHERCHE', 'SUPER_ADMIN')")
public class AuditController {

    private final AuditService service;

    public AuditController(AuditService service) {
        this.service = service;
    }
}
