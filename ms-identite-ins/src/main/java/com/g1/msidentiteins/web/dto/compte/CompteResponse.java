package com.g1.msidentiteins.web.dto.compte;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.g1.msidentiteins.entity.Role;
import com.g1.msidentiteins.entity.StatutCompte;

import java.time.Instant;
import java.util.List;

/**
 * Account fields common to every role. {@code roles}: every role of the account (one person may
 * hold several), in a stable order. Never contains a password or its hash.
 */
public record CompteResponse(
        Long id,
        String nom,
        String prenom,
        String cin,
        String email,
        String telephone,
        List<Role> roles,
        @JsonProperty("statut_compte") StatutCompte statutCompte,
        @JsonProperty("created_at") Instant createdAt,
        @JsonProperty("updated_at") Instant updatedAt,
        @JsonProperty("created_by") String createdBy,
        @JsonProperty("updated_by") String updatedBy) {
}
