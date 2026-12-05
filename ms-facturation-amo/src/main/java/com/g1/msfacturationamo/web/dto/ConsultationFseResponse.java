package com.g1.msfacturationamo.web.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.math.BigDecimal;
import java.time.LocalDate;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ConsultationFseResponse(
        @JsonProperty("fse_id") String fseId,
        @JsonProperty("consultation_id") String consultationId,
        @JsonProperty("ins") String ins,
        @JsonProperty("encounter_id") String encounterId,
        @JsonProperty("inpe_praticien") String inpePraticien,
        @JsonProperty("date_consultation") LocalDate dateConsultation,
        @JsonProperty("code_ngap") String codeNgap,
        @JsonProperty("montant_facture") BigDecimal montantFacture,
        @JsonProperty("statut_fse") String statutFse,
        @JsonProperty("statut_liquidation") String statutLiquidation,
        @JsonProperty("liquidation_id") String liquidationId,
        @JsonProperty("base_tnr") BigDecimal baseTnr,
        @JsonProperty("taux_amo_applique") BigDecimal tauxAmoApplique,
        @JsonProperty("part_amo_remboursee") BigDecimal partAmoRemboursee,
        @JsonProperty("reste_a_charge") BigDecimal resteACharge,
        @JsonProperty("replayed") boolean replayed
) {}
