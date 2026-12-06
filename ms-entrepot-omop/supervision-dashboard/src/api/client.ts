import { getToken } from "../auth/token";
import type {
  CollecteResponse,
  HistoriqueResponse,
  SourceEtat,
  SourceIndicateurs,
} from "../types/supervision";

const API_BASE_URL = (import.meta.env.VITE_API_BASE_URL ?? "").replace(/\/+$/, "");

export class ApiError extends Error {
  status: number;

  constructor(status: number, message: string) {
    super(message);
    this.status = status;
  }
}

async function apiFetch<T>(path: string, init?: RequestInit): Promise<T> {
  const token = getToken();
  const headers = new Headers(init?.headers);
  headers.set("Accept", "application/json");
  if (token) {
    headers.set("Authorization", `Bearer ${token}`);
  }

  let response: Response;
  try {
    response = await fetch(`${API_BASE_URL}${path}`, {
      ...init,
      headers,
    });
  } catch {
    throw new ApiError(
      0,
      "Impossible de joindre le serveur de supervision (vérifiez que ms-entrepot-omop est démarré).",
    );
  }

  if (response.status === 401) {
    throw new ApiError(401, "Session expirée ou jeton manquant (401). Veuillez vous reconnecter.");
  }
  if (response.status === 403) {
    throw new ApiError(403, "Accès refusé : le rôle supervision est requis (403).");
  }
  if (response.status === 503) {
    throw new ApiError(503, "Service d'authentification JWT non configuré côté serveur (503).");
  }

  if (!response.ok) {
    let detail = `Erreur HTTP ${response.status}`;
    try {
      const body = (await response.json()) as { detail?: string };
      if (body?.detail) {
        detail = body.detail;
      }
    } catch {
      // ignore non-JSON error body
    }
    throw new ApiError(response.status, detail);
  }

  return (await response.json()) as T;
}

export function fetchSources(): Promise<SourceEtat[]> {
  return apiFetch<SourceEtat[]>("/supervision/sources");
}

export function fetchIndicateurs(source?: string, code?: string): Promise<SourceIndicateurs[]> {
  const params = new URLSearchParams();
  if (source) params.set("source", source);
  if (code) params.set("code", code);
  const qs = params.toString();
  return apiFetch<SourceIndicateurs[]>(`/supervision/indicateurs${qs ? `?${qs}` : ""}`);
}

export function fetchHistorique(
  source: string,
  code: string,
  du?: string,
  au?: string,
  limite = 1000,
): Promise<HistoriqueResponse> {
  const params = new URLSearchParams({ source, code, limite: String(limite) });
  if (du) params.set("du", du);
  if (au) params.set("au", au);
  return apiFetch<HistoriqueResponse>(`/supervision/historique?${params.toString()}`);
}

export function triggerCollecte(): Promise<CollecteResponse> {
  return apiFetch<CollecteResponse>("/supervision/collecte", { method: "POST" });
}
