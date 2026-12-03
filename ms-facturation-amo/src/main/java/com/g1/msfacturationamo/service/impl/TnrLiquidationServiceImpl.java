package com.g1.msfacturationamo.service.impl;

import com.g1.msfacturationamo.service.LiquidationService;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashMap;
import java.util.Map;

@Service
@ConfigurationProperties(prefix = "amo.rules")
public class TnrLiquidationServiceImpl implements LiquidationService {

    private String version;
    private Map<String, BigDecimal> rates = new HashMap<>();
    private Map<String, BigDecimal> tnrCatalog = new HashMap<>();

    @Override
    public LiquidationResponse liquidate(LiquidationRequest request) {
        return liquidate(request, 1);
    }

    public LiquidationResponse liquidate(LiquidationRequest request, int quantiteParActe) {
        if (quantiteParActe < 1) {
            throw new IllegalArgumentException("La quantité par acte doit être positive.");
        }
        BigDecimal taux = rates.get(request.typeParcours());
        if (taux == null) {
            throw new IllegalArgumentException("Type de parcours AMO inconnu.");
        }
        if (request.actes() == null || request.actes().isEmpty()) {
            throw new IllegalArgumentException("La FSE doit contenir au moins un acte.");
        }

        BigDecimal montantTotalFacture = BigDecimal.ZERO;
        BigDecimal baseTnr = BigDecimal.ZERO;
        for (ActeItem acte : request.actes()) {
            if (acte == null || acte.codeNgap() == null || acte.codeNgap().isBlank()
                    || acte.montantFacture() == null || acte.montantFacture().signum() < 0) {
                throw new IllegalArgumentException("Chaque acte doit préciser un code NGAP et un montant facturé positif ou nul.");
            }
            BigDecimal tnr = tnrCatalog.getOrDefault(acte.codeNgap(), acte.tnr());
            if (tnr == null || tnr.signum() < 0) {
                throw new IllegalArgumentException("Un TNR positif ou nul est requis pour chaque acte.");
            }
            montantTotalFacture = montantTotalFacture.add(acte.montantFacture());
            baseTnr = baseTnr.add(tnr.multiply(BigDecimal.valueOf(quantiteParActe)));
        }

        BigDecimal partAmo = baseTnr.min(montantTotalFacture)
                .multiply(taux)
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal resteACharge = montantTotalFacture.subtract(partAmo).max(BigDecimal.ZERO);

        return new LiquidationResponse(
                request.fseId(), montantTotalFacture, baseTnr, taux,
                partAmo, resteACharge, "EN_COURS_ANALYSE_IA"
        );
    }

    public String getVersion() {
        return version;
    }

    public void setVersion(String version) {
        this.version = version;
    }

    public Map<String, BigDecimal> getRates() {
        return rates;
    }

    public void setRates(Map<String, BigDecimal> rates) {
        this.rates = rates;
    }

    public Map<String, BigDecimal> getTnrCatalog() {
        return tnrCatalog;
    }

    public void setTnrCatalog(Map<String, BigDecimal> tnrCatalog) {
        this.tnrCatalog = tnrCatalog;
    }
}
