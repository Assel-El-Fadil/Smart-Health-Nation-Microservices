package com.g3.msrecherche.service;

import com.g3.msrecherche.dto.comite.DemandeResumeResponse;
import com.g3.msrecherche.entity.StatutProjet;
import com.g3.msrecherche.mapper.ComiteMapper;
import com.g3.msrecherche.repository.DecisionComiteRepository;
import com.g3.msrecherche.repository.ProjetRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;

/**
 * Consultation des demandes et enregistrement des décisions du comité (espace Comité).
 * Responsable : Personne 2.
 * <p>
 * Audit : à brancher quand AuditService (Personne 3) sera prêt.
 */
@Service
@Transactional(readOnly = true)
public class ComiteService {

    private final ProjetRepository projetRepository;
    private final DecisionComiteRepository decisionComiteRepository;

    public ComiteService(ProjetRepository projetRepository,
                         DecisionComiteRepository decisionComiteRepository) {
        this.projetRepository = projetRepository;
        this.decisionComiteRepository = decisionComiteRepository;
    }

    /**
     * Liste les demandes, de la plus ancienne à la plus récente (ordre d'examen).
     *
     * @param statuts statuts à garder ; vide ou null = tous les statuts
     */
    public List<DemandeResumeResponse> listerDemandes(Collection<StatutProjet> statuts) {
        Collection<StatutProjet> filtre = (statuts == null || statuts.isEmpty())
                ? Arrays.asList(StatutProjet.values())
                : statuts;
        return projetRepository.findByStatutInOrderByDateSoumissionAsc(filtre).stream()
                .map(ComiteMapper::toResume)
                .toList();
    }

    // TODO Personne 2 : getDemande (tâche 3), enregistrerDecision (tâche 4)
}
