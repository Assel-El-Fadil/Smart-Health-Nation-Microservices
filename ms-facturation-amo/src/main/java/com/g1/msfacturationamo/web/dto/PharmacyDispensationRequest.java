package com.g1.msfacturationamo.web.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Inbound pharmacy dispensation contract (snake_case on the wire, no patient identity data). */
public record PharmacyDispensationRequest(
        @JsonProperty("dispensation_id") @NotBlank(message = "dispensation_id is required") String dispensationId,
        @JsonProperty("fse_id") @NotBlank(message = "fse_id is required") String fseId,
        @JsonProperty("ins") @NotBlank(message = "ins is required")
        @Pattern(regexp = "^[A-Za-z0-9-]{8,64}$", message = "invalid INS format") String ins,
        @JsonProperty("prescription_reference") @NotBlank(message = "prescription_reference is required") String prescriptionReference,
        @JsonProperty("date_dispensation") @NotNull(message = "date_dispensation is required") LocalDate dateDispensation,
        @JsonProperty("code_produit") @NotBlank(message = "code_produit is required") String codeProduit,
        @JsonProperty("quantite") @Positive(message = "quantite must be positive") int quantite,
        @JsonProperty("montant_facture") @NotNull(message = "montant_facture is required")
        @DecimalMin(value = "0.00", message = "montant_facture must not be negative") BigDecimal montantFacture,
        @JsonProperty("establishment_code") String establishmentCode,
        @JsonProperty("organisme_amo") String organismeAmo,
        @JsonProperty("inpe_pharmacien") String inpePharmacien
) {
}
