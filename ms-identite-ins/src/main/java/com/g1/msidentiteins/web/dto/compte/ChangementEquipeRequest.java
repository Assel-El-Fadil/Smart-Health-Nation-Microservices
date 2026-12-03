package com.g1.msidentiteins.web.dto.compte;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.g1.msidentiteins.entity.EquipeCert;
import jakarta.validation.constraints.NotNull;

/** Moves a CERT analyst to another team. */
public record ChangementEquipeRequest(
        @NotNull @JsonProperty("equipe_affectation") EquipeCert equipeAffectation) {
}
