package com.g3.msrecherche.service;

import com.g3.msrecherche.client.EntrepotOmopClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Statistiques agrégées des cohortes (masquage des effectifs inférieurs au seuil).
 * Responsable : Personne 3.
 */
@Service
@Transactional(readOnly = true)
public class CohorteService {

    private final EntrepotOmopClient entrepotOmopClient;

    public CohorteService(EntrepotOmopClient entrepotOmopClient) {
        this.entrepotOmopClient = entrepotOmopClient;
    }

    // TODO Personne 3 : statistiquesCohorte
}
