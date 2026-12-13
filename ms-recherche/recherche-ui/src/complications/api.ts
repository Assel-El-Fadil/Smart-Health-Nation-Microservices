import { getToken } from "../auth/token";
import { getValidAccessToken } from "../auth/oidc";

// Le frontend embarqué sur 8007 sert la recherche localement, mais l'IA via la gateway.
const gateway =
  import.meta.env.VITE_API_BASE_URL ||
  (import.meta.env.DEV
    ? ""
    : import.meta.env.VITE_GATEWAY_URL || `${location.protocol}//${location.hostname}:8080`);

export const complicationsApi = `${gateway.replace(/\/+$/, "")}/api/v1/complications`;

export type ModelInfo = {
  version: string;
  cible: string;
  modele: string;
  seuil: number;
  colonnes_entree: string[];
  nb_colonnes_entree: number;
  actif: boolean;
};
export type ModelsResponse = { modele_actif: string | null; total: number; modeles: ModelInfo[] };
type Factor = {
  variable: string;
  valeur: number | null;
  contribution: number;
  impact: string;
  description?: string | null;
};
export type Prediction = {
  version_modele: string;
  cible: string;
  probabilite_complication: number;
  risque_eleve: boolean;
  niveau_risque: "FAIBLE" | "MODERE" | "ELEVE";
  seuil_decision: number;
  facteurs_explicatifs: Factor[];
  avertissement?: string | null;
};

export class SessionExpired extends Error {
  constructor() {
    super("Votre session a expiré. Reconnectez-vous pour accéder au modèle.");
  }
}

export async function request<T>(url: string, init: RequestInit = {}): Promise<T> {
  const token =
    (await getValidAccessToken()) ??
    (import.meta.env.DEV && import.meta.env.VITE_DEV_TOKEN ? getToken() : null);
  if (!token) throw new SessionExpired();
  init.signal?.throwIfAborted();

  const response = await fetch(url, {
    ...init,
    headers: {
      Authorization: `Bearer ${token}`,
      ...(init.body ? { "Content-Type": "application/json" } : {}),
    },
  }).catch((error) => {
    if (init.signal?.aborted) throw error;
    throw new Error("Le service IA est injoignable. Réessayez dans quelques instants.");
  });
  if (response.status === 401) throw new SessionExpired();
  if (response.status === 403) throw new Error("Votre compte ne permet pas d’accéder à ce modèle.");
  if (!response.ok) {
    const error = await response.json().catch(() => null);
    throw new Error(typeof error?.detail === "string" ? error.detail : "Le service IA est indisponible.");
  }
  return response.json() as Promise<T>;
}
