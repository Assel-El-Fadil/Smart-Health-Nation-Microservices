package com.g1.msidentiteins.web.dto.compte;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.g1.msidentiteins.entity.EquipeCert;
import com.g1.msidentiteins.entity.StatutAffectation;

public record AnalysteCertResponse(
        CompteResponse compte,
        @JsonProperty("matricule_cert") String matriculeCert,
        @JsonProperty("equipe_affectation") EquipeCert equipeAffectation,
        @JsonProperty("statut_affectation") StatutAffectation statutAffectation) {
}
