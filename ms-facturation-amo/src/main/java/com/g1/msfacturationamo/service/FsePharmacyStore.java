package com.g1.msfacturationamo.service;

import com.g1.msfacturationamo.entity.FsePharmacy;
import com.g1.msfacturationamo.repository.FsePharmacyRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;

/** Short JDBC-only transactions; external ports are never injected or called here. */
@Component
public class FsePharmacyStore {

    private final FsePharmacyRepository repository;

    public FsePharmacyStore(FsePharmacyRepository repository) {
        this.repository = repository;
    }

    @Transactional(propagation = Propagation.REQUIRED)
    public FsePharmacy create(FsePharmacy entity) {
        try {
            return repository.saveAndFlush(entity);
        } catch (DataIntegrityViolationException e) {
            return repository.findBySourceSystemAndIdempotencyKey(
                            entity.getSourceSystem(), entity.getIdempotencyKey())
                    .orElseThrow(() -> e);
        }
    }

    @Transactional(propagation = Propagation.REQUIRED)
    public void reject(Long id, String errorCode) {
        FsePharmacy entity = repository.findById(id).orElseThrow();
        entity.setStatutFse("REJETEE");
        entity.setErrorCode(errorCode);
        entity.setUpdatedAt(Instant.now());
    }

    @Transactional(propagation = Propagation.REQUIRED)
    public void finalizeOk(
            Long id,
            String statutFse,
            String statutLiquidation,
            BigDecimal baseTnr,
            BigDecimal tauxAmoApplique,
            BigDecimal partAmoRembourse,
            BigDecimal resteACharge,
            String liquidationId) {
        FsePharmacy entity = repository.findById(id).orElseThrow();
        entity.setStatutFse(statutFse);
        entity.setStatutLiquidation(statutLiquidation);
        entity.setBaseTnr(baseTnr);
        entity.setTauxAmoApplique(tauxAmoApplique);
        entity.setPartAmoRembourse(partAmoRembourse);
        entity.setResteACharge(resteACharge);
        entity.setLiquidationId(liquidationId);
        entity.setErrorCode(null);
        entity.setUpdatedAt(Instant.now());
    }
}
