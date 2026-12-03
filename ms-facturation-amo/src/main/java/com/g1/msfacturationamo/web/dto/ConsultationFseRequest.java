package com.g1.msfacturationamo.web.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

public record ConsultationFseRequest(
        @JsonProperty("consultation_id") @NotBlank @Size(max = 64) String consultationId,
        @JsonProperty("fse_id") @NotBlank @Size(max = 64) String fseId,
        @JsonProperty("ins") @NotBlank @Size(max = 64) String ins,
        @JsonProperty("encounter_id") @Size(max = 64) String encounterId,
        @JsonProperty("date_consultation") @NotNull LocalDate dateConsultation,
        @JsonProperty("code_ngap") @NotBlank @Size(max = 32) String codeNgap,
        @JsonProperty("montant_facture") @NotNull @DecimalMin("0.00")
        @Digits(integer = 10, fraction = 2) BigDecimal montantFacture,
        @JsonProperty("establishment_code") @Size(max = 64) String establishmentCode,
        @JsonProperty("organisme_amo") @Size(max = 32) String organismeAmo,
        @JsonProperty("inpe_praticien") @NotBlank
        @Pattern(regexp = "^[0-9]{7,12}$", message = "INPE praticien invalide (7 à 12 chiffres requis)")
        String inpePraticien
) {}
