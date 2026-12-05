package com.g3.msrecherche.controller;

import com.g3.msrecherche.dto.comite.DemandeResumeResponse;
import com.g3.msrecherche.entity.StatutProjet;
import com.g3.msrecherche.service.ComiteService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Espace Comité — Responsable : Personne 2.
 * Endpoints :
 *   GET   /api/v1/recherche/comite/demandes        liste des demandes
 *   GET   /api/v1/recherche/comite/demandes/{id}   détails d'une demande (tâche 3)
 *   PATCH /api/v1/recherche/projects/{id}/decision enregistrer la décision du comité (tâche 4)
 */
@RestController
@RequestMapping("/api/v1/recherche")
@PreAuthorize("hasRole('COMITE_RECHERCHE')")
@Tag(name = "Comité", description = "Examen des projets de recherche par le comité")
public class ComiteController {

    private final ComiteService service;

    public ComiteController(ComiteService service) {
        this.service = service;
    }

    @GetMapping("/comite/demandes")
    @Operation(summary = "Lister les demandes",
            description = "Projets triés du plus ancien au plus récent. Sans filtre : tous les statuts. "
                    + "Plusieurs statuts possibles : ?statut=SOUMIS&statut=EN_EVALUATION")
    public List<DemandeResumeResponse> listerDemandes(
            @Parameter(description = "Filtre facultatif sur le statut (répétable)")
            @RequestParam(name = "statut", required = false) List<StatutProjet> statuts) {
        return service.listerDemandes(statuts);
    }
}
