package com.g4.mscertificationdmia.service;

import com.g4.mscertificationdmia.api.ApiException;
import com.g4.mscertificationdmia.audit.AuditAction;
import com.g4.mscertificationdmia.audit.AuditService;
import com.g4.mscertificationdmia.domain.CertificationDossier;
import com.g4.mscertificationdmia.domain.DossierStatus;
import com.g4.mscertificationdmia.domain.RiskClass;
import com.g4.mscertificationdmia.integration.S1AiSystem;
import com.g4.mscertificationdmia.integration.S1Client;
import com.g4.mscertificationdmia.persistence.DossierRepository;
import com.g4.mscertificationdmia.security.CurrentUser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.Map;
import java.util.Objects;

@Service
public class DossierService {

    private static final Logger log = LoggerFactory.getLogger(DossierService.class);

    private final S1Client s1;
    private final DossierRepository dossiers;
    private final AuditService audit;
    private final TransactionTemplate tx;

    public DossierService(S1Client s1, DossierRepository dossiers, AuditService audit, TransactionTemplate tx) {
        this.s1 = s1;
        this.dossiers = dossiers;
        this.audit = audit;
        this.tx = tx;
    }

    /**
     * Opens a dossier (spec 4.1 step 1). S1 is called BEFORE the transaction starts, so no database
     * connection is held while waiting for S1 (up to ~6 s with the retry).
     *
     * 404 unknown aiId, 422 AI_NOT_REGISTERED, 403 not the owner, 409 ACTIVE_DOSSIER_EXISTS, 503 S1_UNAVAILABLE.
     * The risk class never blocks: LOW, MEDIUM and HIGH AIs can all be certified.
     */
    public CertificationDossier open(String aiId, CurrentUser user, String bearerToken) {
        S1AiSystem ai = s1.get(aiId, bearerToken);

        if (!ai.isRegistered()) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "AI_NOT_REGISTERED",
                    "The AI is not registered in S1.");
        }
        if (!Objects.equals(ai.ownerUid(), user.uid())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "You are not the owner of this AI.");
        }
        RiskClass riskClass = requireUsableSnapshot(ai);

        return tx.execute(status -> create(ai, riskClass, user));
    }

    private CertificationDossier create(S1AiSystem ai, RiskClass riskClass, CurrentUser user) {
        if (dossiers.existsByAiIdAndStatusNotIn(ai.aiId(), DossierStatus.terminalStatuses())) {
            throw activeDossierExists();
        }
        CertificationDossier dossier = CertificationDossier.draftFrom(ai, riskClass, user.uid());
        try {
            // flush now so the partial unique index (two simultaneous requests) fails inside this try
            dossiers.saveAndFlush(dossier);
        } catch (DataIntegrityViolationException e) {
            throw activeDossierExists();
        }
        audit.record(AuditAction.DOSSIER_OPENED, "DOSSIER", dossier.getId(),
                Map.of("aiId", ai.aiId(), "riskClass", riskClass.name(), "type", dossier.getType().name()));
        return dossier;
    }

    /** A REGISTERED AI always has a risk class and a name (spec 8.1). Anything else is an S1 contract violation. */
    private RiskClass requireUsableSnapshot(S1AiSystem ai) {
        try {
            if (ai.riskClass() == null || ai.name() == null || ai.organization() == null) {
                throw new IllegalArgumentException("missing field");
            }
            return RiskClass.valueOf(ai.riskClass());
        } catch (IllegalArgumentException e) {
            log.error("S1 returned a REGISTERED AI without a usable risk class, name or organization (aiId={})",
                    ai.aiId());
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "S1_UNAVAILABLE",
                    "The AI registry (S1) returned incomplete data.");
        }
    }

    private static ApiException activeDossierExists() {
        return new ApiException(HttpStatus.CONFLICT, "ACTIVE_DOSSIER_EXISTS",
                "An active dossier already exists for this AI.");
    }
}
