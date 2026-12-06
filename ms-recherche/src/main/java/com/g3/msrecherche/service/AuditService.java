package com.g3.msrecherche.service;

import com.g3.msrecherche.repository.JournalAuditRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Journal d'audit des opérations sensibles.
 * Responsable : Personne 3 (utilisé par tous).
 */
@Service
@Transactional(readOnly = true)
public class AuditService {

    private final JournalAuditRepository journalAuditRepository;

    public AuditService(JournalAuditRepository journalAuditRepository) {
        this.journalAuditRepository = journalAuditRepository;
    }

    // TODO : tracer(action, ressource, details), consulterJournal
}
