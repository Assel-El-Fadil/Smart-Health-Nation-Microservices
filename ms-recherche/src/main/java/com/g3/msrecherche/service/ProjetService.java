package com.g3.msrecherche.service;

import com.g3.msrecherche.repository.ProjetRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Dépôt, consultation et suivi des projets de recherche (espace Chercheur).
 * Responsable : Personne 1.
 */
@Service
@Transactional(readOnly = true)
public class ProjetService {

    private final ProjetRepository projetRepository;

    public ProjetService(ProjetRepository projetRepository) {
        this.projetRepository = projetRepository;
    }

    // TODO Personne 1 : creerProjet, listerMesProjets, getProjet
}
