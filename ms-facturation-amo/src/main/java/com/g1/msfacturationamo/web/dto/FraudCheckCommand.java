package com.g1.msfacturationamo.web.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.math.BigDecimal;

public record FraudCheckCommand(
        String ins,
        @JsonProperty("code_produit") String codeProduit,
        @JsonProperty("montant_facture") BigDecimal montantFacture,
        @JsonProperty("inpe_pharmacien") String inpePharmacien
) {
}
