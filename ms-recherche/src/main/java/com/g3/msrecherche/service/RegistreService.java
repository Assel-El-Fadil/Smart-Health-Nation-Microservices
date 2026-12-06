package com.g3.msrecherche.service;

import com.g3.msrecherche.dto.RegistryResponse;
import com.g3.msrecherche.exception.IntegrationUnavailableException;
import com.g3.msrecherche.exception.ResourceNotFoundException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Consultation des registres de pathologies.
 * Responsable : Personne 3.
 */
@Service
@Transactional
public class RegistreService {

    private final AuditService auditService;

    public RegistreService(AuditService auditService) {
        this.auditService = auditService;
    }

    public RegistryResponse consulterRegistre(String pathology, Authentication authentication) {
        if (pathology == null || pathology.isBlank()) {
            throw new ResourceNotFoundException("Pathologie introuvable.");
        }
        auditService.tracer(
                authentication,
                "CONSULTATION_REGISTRE",
                "registres",
                null);
        throw new IntegrationUnavailableException(
                "Aucun endpoint de registre de pathologies n'est actuellement exposé par ms-entrepot-omop.");
    }
}
