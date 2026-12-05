package com.g1.msfacturationamo.web.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.math.BigDecimal;

/** All amounts stay null in the safe stub: no TNR/NGAP calculation is invented here. */
public record LiquidationResult(
        @JsonProperty("statut_liquidation") String statutLiquidation,
        @JsonProperty("base_tnr") BigDecimal baseTnr,
        @JsonProperty("taux_amo_applique") BigDecimal tauxAmoApplique,
        @JsonProperty("part_amo_remboursee") BigDecimal partAmoRembourse,
        @JsonProperty("reste_a_charge") BigDecimal resteACharge,
        @JsonProperty("liquidation_id") String liquidationId,
        @JsonProperty("code_ngap") String codeNgap
) {
    public LiquidationResult(String statutLiquidation, BigDecimal baseTnr, BigDecimal tauxAmoApplique,
                             BigDecimal partAmoRembourse, BigDecimal resteACharge, String liquidationId) {
        this(statutLiquidation, baseTnr, tauxAmoApplique, partAmoRembourse, resteACharge, liquidationId, null);
    }
}
