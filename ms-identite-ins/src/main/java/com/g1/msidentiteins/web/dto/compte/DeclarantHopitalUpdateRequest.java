package com.g1.msidentiteins.web.dto.compte;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Partial update: null fields are left unchanged. Affectations have their own endpoints. */
public record DeclarantHopitalUpdateRequest(
        @Valid CompteUpdateRequest compte,
        @Size(max = 64) @Pattern(regexp = ".*\\S.*", message = "ne doit pas être vide") @JsonProperty("matricule_professionnel") String matriculeProfessionnel) {
}
