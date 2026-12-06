package com.g3.msrecherche.service;

import com.g3.msrecherche.repository.EntrepotOmopRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Consultation des registres de pathologies.
 * Responsable : Personne 3.
 */
@Service
@Transactional(readOnly = true)
public class RegistreService {

    private final EntrepotOmopRepository entrepotOmopRepository;

    public RegistreService(EntrepotOmopRepository entrepotOmopRepository) {
        this.entrepotOmopRepository = entrepotOmopRepository;
    }

    // TODO Personne 3 : consulterRegistre
}
