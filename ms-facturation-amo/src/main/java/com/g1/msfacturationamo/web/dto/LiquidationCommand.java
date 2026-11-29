package com.g1.msfacturationamo.web.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.math.BigDecimal;
import java.time.LocalDate;

public record LiquidationCommand(
        String ins,
        @JsonProperty("statut_ald") boolean statutAld,
        @JsonProperty("organisme_amo") String organismeAmo,
        @JsonProperty("code_produit") String codeProduit,
        int quantite,
        @JsonProperty("montant_facture") BigDecimal montantFacture,
        @JsonProperty("date_dispensation") LocalDate dateDispensation
) {
}
