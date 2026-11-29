package com.g1.msfacturationamo.service;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public interface LiquidationService {

    LiquidationResponse liquidate(LiquidationRequest request);

    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    record ActeItem(String codeNgap, String libelle, BigDecimal montantFacture, BigDecimal tnr) {}

    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    record LiquidationRequest(
            String fseId,
            String ins,
            String organismeAmo,
            String inpePraticien,
            String typeParcours,
            LocalDate dateSoin,
            List<ActeItem> actes
    ) {}

    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    record LiquidationResponse(
            String fseId,
            BigDecimal montantTotalFacture,
            BigDecimal baseTnr,
            BigDecimal tauxAmoApplique,
            BigDecimal partAmoRemboursee,
            @JsonProperty("reste_a_charge") BigDecimal resteACharge,
            String statutLiquidation
    ) {}
}
