// Jeton JWT fourni par le groupe INS (stocké par le portail / la page de casting).
const TOKEN_KEY = "token";

export type Role = "CHERCHEUR" | "COMITE_RECHERCHE";

export interface Utilisateur {
  nom: string | null;
  email: string | null;
}

export function getToken(): string | null {
  return window.localStorage.getItem(TOKEN_KEY);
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
