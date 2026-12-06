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
  /** Justification du périmètre, en texte libre (lue par le comité). */
  perimetre: string | null;
  /** Périmètre structuré appliqué à l'entrepôt ; null s'il n'est pas renseigné. */
  perimetreStructure: PerimetreRecherche | null;
  statut: StatutProjet;
  dateSoumission: string;
  dateMiseAJour: string;
  /** Décisions du comité (vide tant que le projet n'a pas été décidé). */
  decisions: DecisionProjet[];
}

/** Corps de POST /projects. Le statut (SOUMIS) et le chercheur sont fixés par le serveur. */
export interface CreerProjetRequest {
  titre: string;
  description: string;
  objectif?: string;
  /** Justification du périmètre (texte libre lu par le comité). */
  perimetre: string;
  /** Critères structurés appliqués à l'entrepôt. */
  perimetreStructure: PerimetreRecherche;
}
