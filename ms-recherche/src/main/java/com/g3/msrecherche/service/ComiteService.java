package com.g3.msrecherche.service;

import com.g3.msrecherche.repository.DecisionComiteRepository;
import com.g3.msrecherche.repository.ProjetRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Consultation des demandes et enregistrement des décisions du comité (espace Comité).
 * Responsable : Personne 2.
 */
@Service
@Transactional(readOnly = true)
public class ComiteService {

    private final ProjetRepository projetRepository;
    private final DecisionComiteRepository decisionComiteRepository;
    private final AuditService auditService;

    public ComiteService(ProjetRepository projetRepository,
                         DecisionComiteRepository decisionComiteRepository,
                         AuditService auditService) {
        this.projetRepository = projetRepository;
        this.decisionComiteRepository = decisionComiteRepository;
        this.auditService = auditService;
    }

    // TODO Personne 2 : listerDemandes, getDemande, enregistrerDecision
}
