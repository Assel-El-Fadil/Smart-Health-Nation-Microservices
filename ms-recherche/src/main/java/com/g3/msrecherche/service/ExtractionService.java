package com.g3.msrecherche.service;

import com.g3.msrecherche.repository.EntrepotOmopRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Extraction autorisée des données (colonnes limitées, agrégation inter-régions).
 * Responsable : Personne 3.
 */
@Service
@Transactional(readOnly = true)
public class ExtractionService {

    private final EntrepotOmopRepository entrepotOmopRepository;

    public ExtractionService(EntrepotOmopRepository entrepotOmopRepository) {
        this.entrepotOmopRepository = entrepotOmopRepository;
    }

    // TODO Personne 3 : extraire
}
