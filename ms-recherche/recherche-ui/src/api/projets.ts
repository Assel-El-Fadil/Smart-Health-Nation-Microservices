// API de l'espace Chercheur — projets (Personne 1).
// En mode démo (VITE_USE_MOCKS=true), les appels utilisent les données simulées de projetsMock.ts.
import { apiFetch, MODE_DEMO } from "./client";
import { creerProjetMock, getProjetMock, listerMesProjetsMock } from "./projetsMock";
import type { CreerProjetRequest, ProjetDetail, ProjetResume } from "../types/projet";

/**
 * GET /projects — projets du chercheur authentifié uniquement.
 * Le filtrage par chercheur est fait côté serveur (JWT) ; aucun identifiant dans l'URL.
 */
export function listerMesProjets(): Promise<ProjetResume[]> {
  if (MODE_DEMO) return listerMesProjetsMock();
  return apiFetch<ProjetResume[]>("/projects");
}

/** GET /projects/{id} — 404 si le projet n'existe pas ou n'appartient pas au chercheur. */
export function getProjet(id: number): Promise<ProjetDetail> {
  if (MODE_DEMO) return getProjetMock(id);
  return apiFetch<ProjetDetail>(`/projects/${id}`);
}

/** POST /projects — le statut initial et le chercheur sont choisis par le serveur, jamais par le client. */
export function creerProjet(request: CreerProjetRequest): Promise<ProjetDetail> {
  if (MODE_DEMO) return creerProjetMock(request);
  return apiFetch<ProjetDetail>("/projects", {
    method: "POST",
    body: JSON.stringify(request),
  });
}
