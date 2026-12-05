package com.g1.msidentiteins.web.dto.compte;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Partial update: null fields are left unchanged. Affectations have their own endpoints. */
public record MedecinUpdateRequest(
        @Valid CompteUpdateRequest compte,
        @Size(max = 32) @JsonProperty("numero_ordre") String numeroOrdre,
        @Size(max = 120) @Pattern(regexp = ".*\\S.*", message = "ne doit pas être vide") String specialite) {
}
