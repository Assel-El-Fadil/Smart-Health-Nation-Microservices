// Périmètre de recherche structuré.
// Miroir du type PerimetreRecherche côté backend (ms-recherche).
// Partagé entre l'espace Chercheur (dépôt) et l'espace Comité (lecture) : ne pas renommer les champs.

export interface PerimetreRecherche {
  /** Régions couvertes (libellés). Au moins une. */
  regions: string[];
  /** Début de la période étudiée (ISO yyyy-MM-dd). */
  dateDebut: string;
  /** Fin de la période étudiée (ISO yyyy-MM-dd). */
  dateFin: string;
  /** Sexes inclus. Vide = tous. */
  sexes: string[];
  /** Tranches d'âge incluses. Vide = toutes. */
  tranchesAge: string[];
  /** Codes de diagnostics « système|code » (SNOMED CT). */
  diagnostics: string[];
  /** Codes de mesures « système|code » (LOINC). */
  mesures: string[];
  /** Codes de médicaments « système|code » (RxNorm). */
  medicaments: string[];
  /** Domaines de données demandés. Au moins un. */
  domaines: string[];
  /** Justification libre du périmètre, lue par le comité. */
  justification: string;
}

/** Régions proposées au chercheur (au moins une requise). */
export const REGIONS_PROPOSEES = ["Fès", "Rabat", "Tanger"];

/** Sexes proposés (vide = tous). */
export const SEXES_PROPOSES = ["Homme", "Femme"];

/** Tranches d'âge proposées (vide = toutes). */
export const TRANCHES_AGE_PROPOSEES = [
  "0-4",
  "5-14",
  "15-24",
  "25-34",
  "35-44",
  "45-54",
  "55-64",
  "65-74",
  "75-84",
  "85+",
];

/** Domaines de données proposés (au moins un requis). */
export const DOMAINES_PROPOSES = ["Personne", "Visite", "Diagnostic", "Mesure", "Médicament"];

/** Exemples de format affichés sous les champs de saisie de codes. */
export const EXEMPLE_DIAGNOSTIC = "http://snomed.info/sct|44054006";
export const EXEMPLE_MESURE = "http://loinc.org|4548-4";
export const EXEMPLE_MEDICAMENT = "http://www.nlm.nih.gov/research/umls/rxnorm|6809";

/** Un code « système|code » bien formé : deux parties non vides séparées par un unique « | ». */
export function estCodeValide(code: string): boolean {
  const parties = code.split("|");
  return parties.length === 2 && Boolean(parties[0]?.trim()) && Boolean(parties[1]?.trim());
}
