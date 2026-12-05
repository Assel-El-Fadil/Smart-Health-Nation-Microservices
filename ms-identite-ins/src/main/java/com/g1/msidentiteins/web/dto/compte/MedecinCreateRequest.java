package com.g1.msidentiteins.web.dto.compte;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/** {@code numero_ordre} is optional (unique when present). Affectations: any number, free-text service. */
public record MedecinCreateRequest(
        @Valid @NotNull CompteCreateRequest compte,
        @Size(max = 32) @JsonProperty("numero_ordre") String numeroOrdre,
        @NotBlank @Size(max = 120) String specialite,
        List<@Valid @NotNull AffectationRequest> affectations) {
}
