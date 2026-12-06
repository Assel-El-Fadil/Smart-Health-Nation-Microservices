package com.g3.msrecherche.service;

import com.g3.msrecherche.dto.CohortStatsResponse;
import com.g3.msrecherche.exception.IntegrationUnavailableException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Statistiques agrégées des cohortes (masquage des effectifs inférieurs au seuil).
 * Responsable : Personne 3.
 */
@Service
@Transactional
public class CohorteService {

    private final ProjectAccessService projectAccessService;
    private final AuditService auditService;

    public CohorteService(ProjectAccessService projectAccessService, AuditService auditService) {
        this.projectAccessService = projectAccessService;
        this.auditService = auditService;
    }

    public CohortStatsResponse statistiquesCohorte(Long projectId, Authentication authentication) {
        projectAccessService.requireAcceptedProject(projectId, authentication);
        auditService.tracer(
                authentication,
                "CONSULTATION_STATISTIQUES_COHORTE",
                "projet:" + projectId,
                "Consultation demandée; source cohorte indisponible.");
        throw new IntegrationUnavailableException(
                "Le contrat de statistiques par cohorte n'est pas encore exposé par ms-entrepot-omop. "
                        + "L'endpoint /stats existant fournit uniquement des volumes globaux par table.");
    }
}
