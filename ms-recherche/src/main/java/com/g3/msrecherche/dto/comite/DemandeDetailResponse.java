package com.g3.msrecherche.dto.comite;

import com.g3.msrecherche.entity.StatutProjet;

import java.time.Instant;
import java.util.List;

/**
 * Détail d'une demande : informations nécessaires à l'évaluation par le comité,
 * avec l'historique des décisions (la plus récente en premier).
 */
public record DemandeDetailResponse(
        Long id,
        String titre,
        String description,
        String objectif,
        String perimetre,
        String chercheurId,
        StatutProjet statut,
        Instant dateSoumission,
        Instant dateMiseAJour,
        List<DecisionResponse> decisions) {
}
