package com.g1.msfacturationamo.service;

import com.g1.msfacturationamo.entity.FsePharmacy;
import com.g1.msfacturationamo.web.dto.PharmacyDispensationRequest;
import com.g1.msfacturationamo.web.dto.PharmacyFseResponse;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Locale;

/** Pure mapping between the inbound contract and the persisted FSE (no external calls). */
@Component
public final class FsePharmacyMapper {

    static final String SOURCE_SYSTEM = "PHARMACY_SENTINEL";
    static final String STATUT_RECUE = "RECUE";

    public FsePharmacy newEntity(
            PharmacyDispensationRequest request,
            String idempotencyKey,
            String payloadHash,
            String mode,
            String correlationId) {
        Instant now = Instant.now();
        FsePharmacy entity = new FsePharmacy();
        entity.setSourceSystem(SOURCE_SYSTEM);
        entity.setStatutFse(STATUT_RECUE);
        entity.setMode(mode);
        entity.setPayloadHash(payloadHash);
        entity.setIdempotencyKey(idempotencyKey);
        entity.setCorrelationId(correlationId);
        entity.setFseId(request.fseId());
        entity.setDispensationId(request.dispensationId());
        entity.setIns(normalizedIns(request));
        entity.setPrescriptionReference(request.prescriptionReference());
        entity.setDateDispensation(request.dateDispensation());
        entity.setCodeProduit(request.codeProduit());
        entity.setQuantite(request.quantite());
        entity.setMontantFacture(request.montantFacture());
        entity.setEstablishmentCode(request.establishmentCode());
        entity.setOrganismeAmo(request.organismeAmo());
        entity.setInpePharmacien(request.inpePharmacien());
        entity.setStatutLiquidation(null);
        entity.setErrorCode(null);
        entity.setLiquidationId(null);
        entity.setBaseTnr(null);
        entity.setTauxAmoApplique(null);
        entity.setPartAmoRembourse(null);
        entity.setResteACharge(null);
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        return entity;
    }

    public PharmacyFseResponse toResponse(FsePharmacy entity, boolean idempotent) {
        return new PharmacyFseResponse(
                entity.getFseId(),
                entity.getDispensationId(),
                entity.getIns(),
                entity.getStatutFse(),
                entity.getStatutLiquidation(),
                entity.getBaseTnr(),
                entity.getTauxAmoApplique(),
                entity.getPartAmoRembourse(),
                entity.getResteACharge(),
                idempotent,
                entity.getMode(),
                entity.getCorrelationId());
    }

    static String normalizedIns(PharmacyDispensationRequest request) {
        String ins = request.ins();
        return ins == null ? "" : ins.trim().toUpperCase(Locale.ROOT);
    }
}
