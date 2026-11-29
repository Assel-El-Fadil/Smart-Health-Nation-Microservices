package com.g1.msidentiteins.web.dto.compte;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** A receptionist works for one établissement at a time: the account starts with that ACTIVE affectation. */
public record ReceptionnisteCreateRequest(
        @Valid @NotNull CompteCreateRequest compte,
        @NotBlank @Size(max = 64) @JsonProperty("etablissement_id") String etablissementId,
        @Size(max = 120) @JsonProperty("service_affectation") String serviceAffectation) {
}
