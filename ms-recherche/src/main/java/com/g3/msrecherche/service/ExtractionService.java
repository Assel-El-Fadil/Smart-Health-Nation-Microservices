package com.g3.msrecherche.service;

import com.g3.msrecherche.client.EntrepotOmopClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Extraction autorisée des données (colonnes limitées, agrégation inter-régions).
 * Responsable : Personne 3.
 */
@Service
@Transactional(readOnly = true)
public class ExtractionService {

    private final EntrepotOmopClient entrepotOmopClient;

    public ExtractionService(EntrepotOmopClient entrepotOmopClient) {
        this.entrepotOmopClient = entrepotOmopClient;
    }

    // TODO Personne 3 : extraire
}
