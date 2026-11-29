package com.g1.msfacturationamo.web.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.math.BigDecimal;

/** Response of POST /api/v1/fse/pharmacy; amounts are null in safe STUB mode. */
public record PharmacyFseResponse(
        @JsonProperty("fse_id") String fseId,
        @JsonProperty("dispensation_id") String dispensationId,
        @JsonProperty("ins") String ins,
        @JsonProperty("statut_fse") String statutFse,
        @JsonProperty("statut_liquidation") String statutLiquidation,
        @JsonProperty("base_tnr") BigDecimal baseTnr,
        @JsonProperty("taux_amo_applique") BigDecimal tauxAmoApplique,
        @JsonProperty("part_amo_remboursee") BigDecimal partAmoRembourse,
        @JsonProperty("reste_a_charge") BigDecimal resteACharge,
        @JsonProperty("idempotent") boolean idempotent,
        @JsonProperty("mode") String mode,
        @JsonProperty("correlation_id") String correlationId
) {
}
