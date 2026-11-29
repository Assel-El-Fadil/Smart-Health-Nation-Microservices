package com.g1.msidentiteins.web.dto.compte;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.g1.msidentiteins.entity.Role;
import com.g1.msidentiteins.entity.StatutCompte;

import java.time.Instant;

/** Account fields common to every role. Never contains the password or its hash. */
public record CompteResponse(
        Long id,
        String nom,
        String prenom,
        String email,
        String telephone,
        Role role,
        @JsonProperty("statut_compte") StatutCompte statutCompte,
        @JsonProperty("created_at") Instant createdAt,
        @JsonProperty("updated_at") Instant updatedAt,
        @JsonProperty("created_by") String createdBy,
        @JsonProperty("updated_by") String updatedBy) {
}
