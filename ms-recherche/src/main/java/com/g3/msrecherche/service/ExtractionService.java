package com.g3.msrecherche.service;

import com.g3.msrecherche.dto.ExtractionResponse;
import com.g3.msrecherche.exception.IntegrationUnavailableException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Extraction autorisée des données (colonnes limitées, agrégation inter-régions).
 * Responsable : Personne 3.
 */
@Service
@Transactional
public class ExtractionService {

    private final ProjectAccessService projectAccessService;
    private final AuditService auditService;

    public ExtractionService(ProjectAccessService projectAccessService, AuditService auditService) {
        this.projectAccessService = projectAccessService;
        this.auditService = auditService;
    }

    public ExtractionResponse extraire(Long projectId, Authentication authentication) {
        projectAccessService.requireAcceptedProject(projectId, authentication);
        auditService.tracer(
                authentication,
                "DEMANDE_EXTRACTION",
                "projet:" + projectId,
                "Demande non exécutée; contrat d'extraction OMOP indisponible.");
        throw new IntegrationUnavailableException(
                "Aucun endpoint d'extraction n'est actuellement exposé par ms-entrepot-omop. "
                        + "Aucune donnée n'a été extraite.");
    }
}
