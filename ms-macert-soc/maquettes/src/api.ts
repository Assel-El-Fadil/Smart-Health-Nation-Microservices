/**
 * Contrat d'API de S3 côté front : types d'échange (snake_case, identiques au JSON)
 * et catalogue des endpoints (§9.1 du document v2.2).
 *
 * La maquette n'appelle pas le réseau : chaque écran indique l'endpoint qu'il utilisera
 * (voir la page « Contrat API » et les notes pour les développeurs). Le front définitif
 * remplacera les données de src/data.ts par des appels `fetch` vers ces routes.
 */
import type {
  DecisionS2,
  DestinataireType,
  Gravite,
  Groupe,
  SourceService,
  StatutIncident,
  StatutM2,
  StatutRecommandation,
  TypeEvenement,
  TypeIncident,
} from "./domain";

export const PREFIXE = "/api/v1/macert";

/* ------------------------------------------------------------------ */
/* Types d'échange                                                     */
/* ------------------------------------------------------------------ */

export type EntreeHistorique = {
  date: string;
  auteur: string;
  libelle: string;
  automatique?: boolean;
  /** Entrée réservée au CERT (enquête M4, alertes) : filtrée par le serveur pour le RSSI. */
  interne?: boolean;
};

export type Message = { auteur: string; role: "ANALYSTE_CERT" | "DECLARANT_HOPITAL"; contenu: string; date: string };

export type AccesM4 = {
  date: string;
  action: "C" | "R" | "U" | "D" | "E";
  dossier_ref: string;
  etablissement_id: string;
  ip: string;
};

export type Audit = {
  audit_id: string;
  compte_uid: string;
  debut: string;
  fin: string;
  motif: string;
  lance_par: string;
  lance_le: string;
  nb_resultats: number;
  acces: AccesM4[];
};

export type NotificationM2 = {
  statut: StatutM2;
  tentatives: number;
  reference_s2?: string;
  derniere_tentative?: string;
  classe_risque?: "MINIMAL" | "LIMITE" | "ELEVE" | "INACCEPTABLE" | null;
};

export type DecisionS2Recue = {
  reference_s2: string;
  decision: DecisionS2;
  date_decision: string;
  commentaire: string;
};

export type PieceJointe = {
  id: string;
  nom: string;
  taille_ko: number;
  ajoutee_par: string;
  ajoutee_le: string;
  sha256: string;
};

export type Cloture = {
  cause_racine: string;
  mesures: string;
  lecons: string;
  notification_cndp: boolean;
  signalement_macert_national: boolean;
};

/** GET /incidents/{numero} */
export type Incident = {
  numero: string;
  type: TypeIncident;
  titre: string;
  description: string;
  gravite: Gravite;
  gravite_estimee: Gravite;
  statut: StatutIncident;
  etablissement_id: string | null;
  origine: "DECLARATION" | "ALERTE";
  declarant?: string;
  date_detection: string;
  date_declaration: string;
  echeance_qualification: string;
  date_qualification?: string;
  analyste?: string;
  ia_id?: string;
  certificat_id?: string;
  perimetre?: string;
  compte_uid?: string;
  cible?: string;
  justification?: string;
  evenements: string[];
  notification_m2: NotificationM2;
  decisions_s2: DecisionS2Recue[];
  historique: EntreeHistorique[];
  messages: Message[];
  audits: Audit[];
  pieces_jointes: PieceJointe[];
  cloture?: Cloture;
};

/** POST /evenements (porte commune) + champs ajoutés par S3 */
export type Evenement = {
  evenement_id: string;
  source: SourceService;
  type: TypeEvenement;
  gravite_estimee: Gravite;
  date_detection: string;
  recu_le: string;
  compte_uid: string | null;
  etablissement_id: string | null;
  cible: string;
  description: string;
  references: string[];
  incident_id: string;
  regroupe: boolean;
};

/** GET /recommandations/{id} */
export type Recommandation = {
  id: string;
  incident_numero: string;
  gravite: Gravite;
  destinataire_type: DestinataireType;
  groupe?: Groupe;
  service?: string;
  etablissement_id?: string;
  action: string;
  contexte: string;
  echeance: string;
  statut: StatutRecommandation;
  cree_le: string;
  cree_par: string;
  commentaire?: string;
  confirme_par?: string;
  confirme_le?: string;
};

/** GET /admin/referents */
export type Referent = {
  uid: string;
  nom: string;
  groupe: Groupe;
  service: string;
  suppleant: boolean;
};

/** GET /admin/sources */
export type SourceAdmin = {
  service: SourceService;
  groupe: Groupe;
  active: boolean;
  derniere_alerte: string | null;
};

/** Format d'erreur commun G1 (§15). */
export type ErreurApi = {
  status: number;
  error: string;
  code: string;
  message: string;
  path: string;
  timestamp: string;
};

/** Réponse paginée commune (§8.3). */
export type Page<T> = { content: T[]; page: number; size: number; total: number };

/** Taille de page utilisée par les écrans (le serveur accepte ?page=&size=, 20 par défaut). */
export const TAILLE_PAGE = 10;

/* ------------------------------------------------------------------ */
/* Erreurs (§8.4, §15) et leur traitement à l'écran                    */
/* ------------------------------------------------------------------ */

/** Réponses d'erreur que l'on peut simuler depuis la barre du haut (« Démo : prochain appel »). */
export type ModeApi = "" | "lent" | "401" | "403" | "404" | "409" | "422" | "429" | "503" | "500";

export type ErreurAffichee = ErreurApi & {
  correlation_id: string;
  titre: string;
  conseil: string;
  /** Le client peut-il renvoyer la même requête (même Idempotency-Key) ? */
  rejouable: boolean;
};

export const ERREURS: Record<Exclude<ModeApi, "" | "lent">, Omit<ErreurAffichee, "path" | "timestamp" | "correlation_id">> = {
  "401": { status: 401, error: "Unauthorized", code: "UNAUTHENTICATED", message: "Jeton expiré.", titre: "Votre session a expiré", conseil: "Reconnectez-vous avec Smart Health ID : vous reviendrez sur cette page.", rejouable: true },
  "403": { status: 403, error: "Forbidden", code: "FORBIDDEN", message: "Rôle insuffisant pour cette ressource.", titre: "Accès refusé", conseil: "Votre rôle ne permet pas cette action. La tentative est tracée.", rejouable: false },
  "404": { status: 404, error: "Not Found", code: "INCIDENT_INCONNU", message: "Incident inexistant ou d’un autre établissement.", titre: "Incident introuvable", conseil: "Ce numéro n’existe pas, ou il appartient à un autre établissement que le vôtre.", rejouable: false },
  "409": { status: 409, error: "Conflict", code: "CONFLIT_VERSION", message: "Incident modifié entre-temps.", titre: "L’incident a été modifié entre-temps", conseil: "Un autre analyste a agi sur cet incident pendant votre saisie. Relisez-le, puis refaites votre action : votre saisie est conservée.", rejouable: false },
  "422": { status: 422, error: "Unprocessable Entity", code: "TRANSITION_INTERDITE", message: "Action impossible dans le statut actuel.", titre: "Action impossible dans le statut actuel", conseil: "Le statut de l’incident ne permet pas cette action (machine d’états §9.7). Relisez l’incident.", rejouable: false },
  "429": { status: 429, error: "Too Many Requests", code: "TROP_DE_REQUETES", message: "Limite de débit atteinte.", titre: "Trop de requêtes", conseil: "Patientez 30 secondes (en-tête Retry-After) puis réessayez : votre saisie est conservée.", rejouable: true },
  "503": { status: 503, error: "Service Unavailable", code: "SERVICE_INDISPONIBLE", message: "S3 indisponible.", titre: "maCERT-Santé est momentanément indisponible", conseil: "La gateway a répondu à la place de S3. Réessayez dans quelques instants : votre saisie est conservée. En cas d’urgence vitale, appelez la permanence du maCERT.", rejouable: true },
  "500": { status: 500, error: "Internal Server Error", code: "ERREUR_INTERNE", message: "Erreur non prévue.", titre: "Erreur inattendue", conseil: "Réessayez plus tard. Si l’erreur persiste, transmettez la référence ci-dessous à l’équipe G4.", rejouable: true },
};

export const MODES_API: { value: ModeApi; label: string }[] = [
  { value: "", label: "Réponse normale" },
  { value: "lent", label: "Réponse lente (chargement)" },
  { value: "401", label: "401 Session expirée" },
  { value: "403", label: "403 Accès refusé" },
  { value: "404", label: "404 Incident inconnu" },
  { value: "409", label: "409 Conflit de version" },
  { value: "422", label: "422 Transition interdite" },
  { value: "429", label: "429 Trop de requêtes" },
  { value: "503", label: "503 S3 indisponible" },
  { value: "500", label: "500 Erreur interne" },
];

/* ------------------------------------------------------------------ */
/* Catalogue des endpoints (§9.1)                                      */
/* ------------------------------------------------------------------ */

export type Endpoint = {
  id: string;
  methode: "GET" | "POST" | "PATCH" | "PUT" | "DELETE";
  route: string;
  roles: string;
  ecrans: string;
};

export const ENDPOINTS: Endpoint[] = [
  { id: "declarer", methode: "POST", route: "/incidents", roles: "DECLARANT_HOPITAL", ecrans: "Déclarer un incident" },
  { id: "lister", methode: "GET", route: "/incidents?statut=&gravite=&type=&etablissement=&du=&au=", roles: "DECLARANT_HOPITAL (son établissement), ANALYSTE_CERT", ecrans: "Accueil RSSI, Mes incidents, File des incidents, Tableau de bord SOC" },
  { id: "detail", methode: "GET", route: "/incidents/{numero}", roles: "idem", ecrans: "Suivi d’un incident, Poste de l’analyste" },
  { id: "assigner", methode: "POST", route: "/incidents/{numero}/assignation", roles: "ANALYSTE_CERT", ecrans: "File des incidents, Fenêtre « Assigner »" },
  { id: "qualifier", methode: "POST", route: "/incidents/{numero}/qualification", roles: "ANALYSTE_CERT", ecrans: "Fenêtre « Qualifier »" },
  { id: "fausse-alerte", methode: "POST", route: "/incidents/{numero}/fausse-alerte", roles: "ANALYSTE_CERT", ecrans: "Fenêtre « Fausse alerte »" },
  { id: "messages-post", methode: "POST", route: "/incidents/{numero}/messages", roles: "DECLARANT_HOPITAL (son incident), ANALYSTE_CERT", ecrans: "Échanges RSSI ↔ analyste" },
  { id: "messages-get", methode: "GET", route: "/incidents/{numero}/messages", roles: "idem", ecrans: "Échanges RSSI ↔ analyste" },
  { id: "pj-post", methode: "POST", route: "/incidents/{numero}/pieces-jointes", roles: "DECLARANT_HOPITAL (son incident), ANALYSTE_CERT", ecrans: "Déclaration (étape 3), onglet Pièces jointes, preuve M4" },
  { id: "pj-get", methode: "GET", route: "/incidents/{numero}/pieces-jointes", roles: "idem", ecrans: "Onglet Pièces jointes" },
  { id: "pj-telecharger", methode: "GET", route: "/pieces-jointes/{id}", roles: "idem", ecrans: "Onglet Pièces jointes" },
  { id: "audit-post", methode: "POST", route: "/incidents/{numero}/audits", roles: "ANALYSTE_CERT", ecrans: "Onglet Enquête M4" },
  { id: "audit-get", methode: "GET", route: "/incidents/{numero}/audits", roles: "ANALYSTE_CERT", ecrans: "Onglet Enquête M4" },
  { id: "m2-get", methode: "GET", route: "/incidents/{numero}/notifications-m2", roles: "ANALYSTE_CERT, SUPER_ADMIN", ecrans: "Onglet Notification M2, Administration › Supervision M2" },
  { id: "m2-renvoi", methode: "POST", route: "/incidents/{numero}/notifications-m2/renvoi", roles: "ANALYSTE_CERT", ecrans: "Onglet Notification M2 (après ECHEC)" },
  { id: "reco-post", methode: "POST", route: "/incidents/{numero}/recommandations", roles: "ANALYSTE_CERT", ecrans: "Fenêtre « Nouvelle recommandation »" },
  { id: "rattacher", methode: "POST", route: "/incidents/{numero}/evenements/{evenement_id}", roles: "ANALYSTE_CERT", ecrans: "Onglet Alertes regroupées" },
  { id: "detacher", methode: "DELETE", route: "/incidents/{numero}/evenements/{evenement_id}", roles: "ANALYSTE_CERT", ecrans: "Onglet Alertes regroupées" },
  { id: "cloturer", methode: "POST", route: "/incidents/{numero}/cloture", roles: "ANALYSTE_CERT", ecrans: "Fenêtre « Clôturer »" },
  { id: "reco-lister", methode: "GET", route: "/recommandations?groupe=&service=&statut=&en_retard=", roles: "Référent (son service), DECLARANT_HOPITAL (son établissement), ANALYSTE_CERT", ecrans: "Mes recommandations, Suivi des recommandations" },
  { id: "reco-detail", methode: "GET", route: "/recommandations/{id}", roles: "Référent, DECLARANT_HOPITAL (destinataires), ANALYSTE_CERT", ecrans: "Détail d’une recommandation" },
  { id: "reco-patch", methode: "PATCH", route: "/recommandations/{id}", roles: "ANALYSTE_CERT", ecrans: "Onglet Recommandations (modifier, annuler)" },
  { id: "reco-confirmer", methode: "POST", route: "/recommandations/{id}/confirmation", roles: "Référent, DECLARANT_HOPITAL", ecrans: "Confirmer / signaler un blocage" },
  { id: "evenement-post", methode: "POST", route: "/evenements", roles: "Jeton système d’une source autorisée", ecrans: "— (appelé par les 7 services sources)" },
  { id: "evenements-get", methode: "GET", route: "/evenements?source=&rattache=&du=&au=", roles: "ANALYSTE_CERT", ecrans: "Alertes entrantes, flux du SOC" },
  { id: "evenement-get", methode: "GET", route: "/evenements/{id}", roles: "La source émettrice, ANALYSTE_CERT", ecrans: "Détail d’une alerte" },
  { id: "decision-s2", methode: "POST", route: "/incidents/{numero}/decisions-s2", roles: "Jeton système sub = ms-certification-dm-ia", ecrans: "— (appelé par S2) ; affiché dans l’onglet M2" },
  { id: "referentiels", methode: "GET", route: "/referentiels", roles: "Tout jeton valide", ecrans: "Listes déroulantes, page Référentiels" },
  { id: "indicateurs", methode: "GET", route: "/indicateurs?du=&au=", roles: "ANALYSTE_CERT, SUPER_ADMIN, DECLARANT_HOPITAL (son établissement)", ecrans: "Indicateurs (analyste, admin, RSSI), Accueil RSSI, Tableau de bord SOC" },
  { id: "rapport-pdf", methode: "GET", route: "/indicateurs/rapport.pdf?du=&au=", roles: "ANALYSTE_CERT, SUPER_ADMIN", ecrans: "Bouton « Exporter le rapport (PDF) »" },
  { id: "referents", methode: "GET", route: "/admin/referents · POST · DELETE /admin/referents/{uid}", roles: "SUPER_ADMIN", ecrans: "Administration › Référents" },
  { id: "sources", methode: "GET", route: "/admin/sources · PUT /admin/sources/{service}", roles: "SUPER_ADMIN", ecrans: "Administration › Sources autorisées" },
];

export const endpoint = (id: string) => {
  const e = ENDPOINTS.find((item) => item.id === id);
  return e ? `${e.methode} ${PREFIXE}${e.route.split(" · ")[0].split("?")[0]}` : id;
};
