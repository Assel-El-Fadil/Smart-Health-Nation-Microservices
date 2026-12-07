// Jeton JWT fourni par le groupe INS (stocké par le portail / la page de casting).
const TOKEN_KEY = "token";

// En développement local, si aucun token n'est présent, injecte le token de dev
// défini dans VITE_DEV_TOKEN (signé avec la clé DEV_JWT_SECRET du backend dev).
if (import.meta.env.DEV && import.meta.env.VITE_DEV_TOKEN && !localStorage.getItem(TOKEN_KEY)) {
  localStorage.setItem(TOKEN_KEY, import.meta.env.VITE_DEV_TOKEN as string);
}

export type Role = "CHERCHEUR" | "COMITE_RECHERCHE";

export interface Utilisateur {
  nom: string | null;
  email: string | null;
}

export function getToken(): string | null {
  return window.sessionStorage.getItem(TOKEN_KEY) ?? window.localStorage.getItem(TOKEN_KEY);
}

const DELAI_SESSION_MS = 3000;

/**
 * Récupère le jeton G1 auprès de la page de choix des espaces (space-selector-ui).
 *
 * Cette page ouvre l'espace dans un nouvel onglet : on lui demande le jeton
 * ("recherche:session-demandee") et elle répond { type: "recherche:session", jeton }.
 * Seuls les messages venant de cette fenêtre et de l'origine VITE_CASTING_URL sont acceptés.
 * Le jeton est gardé en sessionStorage (limité à l'onglet). Sans ouvreur, ou sans réponse
 * dans le délai, on continue avec le jeton déjà stocké.
 */
export function recevoirJetonDuSelecteur(): Promise<void> {
  const ouvreur: Window | null = window.opener;
  const casting = import.meta.env.VITE_CASTING_URL;
  if (!ouvreur || !casting) return Promise.resolve();

  let origine: string;
  try {
    origine = new URL(casting).origin;
  } catch {
    return Promise.resolve();
  }

  return new Promise((resolve) => {
    const terminer = () => {
      window.removeEventListener("message", recevoir);
      window.clearTimeout(minuterie);
      resolve();
    };
    function recevoir(event: MessageEvent) {
      if (event.origin !== origine || event.source !== ouvreur
          || event.data?.type !== "recherche:session" || typeof event.data.jeton !== "string") return;
      window.sessionStorage.setItem(TOKEN_KEY, event.data.jeton);
      terminer();
    }
    const minuterie = window.setTimeout(terminer, DELAI_SESSION_MS);
    window.addEventListener("message", recevoir);
    try {
      ouvreur.postMessage("recherche:session-demandee", origine);
    } catch {
      terminer();
    }
  });
}

/** Claims du JWT (affichage uniquement : la signature est vérifiée par le backend). */
function getClaims(): Record<string, unknown> {
  const payload = getToken()?.split(".")[1];
  if (!payload) return {};
  try {
    const base64 = payload.replace(/-/g, "+").replace(/_/g, "/");
    const octets = Uint8Array.from(window.atob(base64), (c) => c.charCodeAt(0));
    const claims: unknown = JSON.parse(new TextDecoder().decode(octets));
    return typeof claims === "object" && claims !== null ? (claims as Record<string, unknown>) : {};
  } catch {
    return {};
  }
}

/** Rôles lus dans le claim "roles" (le backend revérifie toujours). */
export function getRoles(): string[] {
  const roles = getClaims().roles;
  if (typeof roles === "string") return [roles];
  return Array.isArray(roles) ? roles.filter((r): r is string => typeof r === "string") : [];
}

/** Nom et e-mail de l'utilisateur connecté, pour l'en-tête. */
export function getUtilisateur(): Utilisateur {
  const claims = getClaims();
  return {
    nom: typeof claims.name === "string" ? claims.name : null,
    email: typeof claims.email === "string" ? claims.email : null,
  };
}
