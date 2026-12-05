package com.g1.msidentiteins.web.dto.compte;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.g1.msidentiteins.entity.StatutAffectation;
import com.g1.msidentiteins.entity.UniteAgence;

/** An AGENT_AGENCE account with its agency data. */
public record AgentAgenceResponse(
        CompteResponse compte,
        @JsonProperty("matricule_agence") String matriculeAgence,
        @JsonProperty("unite_affectation") UniteAgence uniteAffectation,
        @JsonProperty("statut_affectation") StatutAffectation statutAffectation) {
}
