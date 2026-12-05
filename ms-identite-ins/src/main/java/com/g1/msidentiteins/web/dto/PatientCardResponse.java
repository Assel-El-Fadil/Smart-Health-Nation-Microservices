
package com.g1.msidentiteins.web.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.g1.msidentiteins.entity.IdentityStatus;

import java.time.LocalDate;
import java.util.List;

/**
 * Patient card ({@code GET /api/v1/ins/{ins}}, {@code /by-cnie/{cnie}}, and the match answer): identity,
 * trust status, insurance rights (AMO, ALD), hospital IPPs, and the match status / score when relevant.
 */
public record PatientCardResponse(
                String ins,
                String cnie,
                String nom,
                String prenom,
                @JsonProperty("nom_complet") String nomComplet,
                @JsonProperty("date_naissance") LocalDate dateNaissance,
                String sexe,
                IdentityStatus statut,
                @JsonProperty("merged_into_ins") String mergedIntoIns,
                @JsonProperty("organisme_amo") String organismeAmo,
                @JsonProperty("droits_ouverts") boolean droitsOuverts,
                @JsonProperty("statut_ald") boolean statutAld,
                List<IppRef> ipps,
                @JsonProperty("match_status") String matchStatus,
                @JsonProperty("match_score") Double matchScore) {
}
