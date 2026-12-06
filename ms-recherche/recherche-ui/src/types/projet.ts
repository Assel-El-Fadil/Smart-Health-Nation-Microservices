// Types de l'espace Chercheur — projets — miroir des DTO backend (com.g3.msrecherche).
import type { PerimetreRecherche } from "./perimetre";

export type StatutProjet = "SOUMIS" | "EN_EVALUATION" | "ACCEPTE" | "REFUSE";

export type TypeDecision = "ACCEPTE" | "REFUSE";

/** Ligne de la liste « Mes projets » (GET /projects). */
export interface ProjetResume {
  id: number;
  titre: string;
  statut: StatutProjet;
  dateSoumission: string;
}

/** Décision du comité rendue sur un projet (miroir de DecisionResponse). */
export interface DecisionProjet {
  id: number;
  projetId: number;
  decision: TypeDecision;
  commentaire: string | null;
  membreComiteId: string;
  dateDecision: string;
}

/** Détail d'un projet (GET /projects/{id}). */
export interface ProjetDetail {
  id: number;
  titre: string;
  description: string;
  objectif: string | null;
  statut: StatutProjet;
  perimetre: PerimetreRecherche | null;
  dateSoumission: string;
  dateMiseAJour: string;
  /** Décision du comité, ou null tant que le projet n'a pas été décidé. */
  decision: DecisionProjet | null;
}

/** Corps de POST /projects. Le statut (SOUMIS) et le chercheur sont fixés par le serveur. */
export interface CreerProjetRequest {
  titre: string;
  description: string;
  objectif?: string;
  perimetre: PerimetreRecherche;
}
