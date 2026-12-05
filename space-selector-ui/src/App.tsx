import { useEffect, useState } from "react";
import { clearToken, decodeToken, getToken } from "./auth/token";
import { ROLE_TO_SPACE } from "./auth/roleSpaces";
import type { AccessibleSpace } from "./types/auth";
import fullLogo from "./assets/logo.svg";
import logoIcon from "./assets/logo-icon.svg";

type PageState =
  | { status: "loading" }
  | { status: "error" }
  | { status: "unauthorized"; profile: UserProfile }
  | { status: "ready"; spaces: AccessibleSpace[]; profile: UserProfile };

interface UserProfile {
  name: string | null;
  email: string | null;
  organization: string | null;
}

function getAccessibleSpaces(roles: string[]): AccessibleSpace[] {
  const spacesByPath = new Map<string, AccessibleSpace>();

  for (const role of roles) {
    const space = ROLE_TO_SPACE[role];
    if (space) {
      spacesByPath.set(space.path, space);
    }
  }

  return [...spacesByPath.values()];
}

export default function App() {
  const [pageState, setPageState] = useState<PageState>({ status: "loading" });
  const [profileOpen, setProfileOpen] = useState(false);

  useEffect(() => {
    try {
      const token = getToken();
      if (!token) {
        setPageState({ status: "error" });
        return;
      }

      const { claims, roles } = decodeToken(token);
      const profile: UserProfile = {
        name: typeof claims.name === "string" ? claims.name : null,
        email: typeof claims.email === "string" ? claims.email : null,
        organization:
          typeof claims.organization === "string"
            ? claims.organization
            : null,
      };
      const spaces = getAccessibleSpaces(roles);
      setPageState(
        spaces.length > 0
          ? { status: "ready", spaces, profile }
          : { status: "unauthorized", profile },
      );
    } catch {
      setPageState({ status: "error" });
    }
  }, []);

  const profile =
    pageState.status === "ready" || pageState.status === "unauthorized"
      ? pageState.profile
      : null;
  const displayName =
    profile?.name ?? profile?.email ?? "Utilisateur connecté";
  const initials = profile?.name
    ? profile.name
        .replace(/^(dr\.?|pr\.?)\s+/i, "")
        .split(/\s+/)
        .slice(0, 2)
        .map((part) => part.charAt(0))
        .join("")
        .toUpperCase()
    : profile?.email?.charAt(0).toUpperCase() ?? "U";

  function handleLogout() {
    clearToken();
    setProfileOpen(false);
    setPageState({ status: "error" });
  }

  return (
    <main className="portal-page">
      <header className="topbar">
        <div className="topbar-content">
          <div className="header-brand">
            <picture className="brand-logo">
              <source media="(max-width: 520px)" srcSet={logoIcon} />
              <img
                className="brand-logo-image"
                src={fullLogo}
                alt="Smart Health Nation – Maroc 2030"
              />
            </picture>
            <div className="mobile-brand-text" aria-hidden="true">
              <span>SMART HEALTH NATION</span>
              <span>MAROC 2030</span>
            </div>
            <span className="brand-divider" aria-hidden="true" />
            <div className="platform-brand">
              <p>PLATEFORME HOSPITALIÈRE NATIONALE</p>
              <span>Portail de Recherche &amp; Gouvernance Clinique</span>
            </div>
          </div>

          <div className="profile-menu-container">
            <button
              className="profile-trigger"
              type="button"
              aria-expanded={profileOpen}
              aria-haspopup="menu"
              onClick={() => setProfileOpen((isOpen) => !isOpen)}
            >
              <span className="profile-avatar" aria-hidden="true">
                {initials}
              </span>
              <span className="profile-copy">
                <span className="profile-email">{displayName}</span>
                <span className="profile-caption">
                  {profile?.organization ?? profile?.email ?? "Session active"}
                </span>
              </span>
              <svg className="profile-chevron" viewBox="0 0 20 20" aria-hidden="true">
                <path d="m5 7.5 5 5 5-5" />
              </svg>
            </button>
            {profileOpen && (
              <div className="profile-menu" role="menu">
                <p className="profile-menu-heading">
                  {profile?.email ?? displayName}
                </p>
                <button
                  className="logout-action"
                  type="button"
                  role="menuitem"
                  onClick={handleLogout}
                >
                  Se déconnecter
                </button>
              </div>
            )}
          </div>
        </div>
      </header>

      <section className="welcome-banner" aria-labelledby="page-title">
        <p className="welcome-label">
          <img
            className="welcome-hospital-icon"
            src={logoIcon}
            alt=""
            aria-hidden="true"
          />
          {profile?.organization ?? "Portail hospitalier"} · Accès authentifié
        </p>
        <h1 id="page-title">Bienvenue sur votre espace de travail</h1>
        <p className="welcome-description">
          Sélectionnez l’espace auquel vous souhaitez accéder.
        </p>
      </section>

      <section className="spaces-section" aria-label="Espaces disponibles">
        {pageState.status === "loading" && (
          <p className="status-message" role="status">
            Chargement de vos accès…
          </p>
        )}

        {pageState.status === "error" && (
          <div className="notice notice-error" role="alert">
            <h2>Session indisponible</h2>
            <p>
              Votre session est absente ou invalide. Veuillez vous reconnecter
              pour continuer.
            </p>
          </div>
        )}

        {pageState.status === "unauthorized" && (
          <div className="notice notice-empty" role="status">
            <h2>Accès non autorisé</h2>
            <p>Aucun espace n’est associé à votre compte.</p>
          </div>
        )}

        {pageState.status === "ready" && (
          <>
            <div className="space-grid">
              {pageState.spaces.map((space) => {
                const isResearcherSpace = space.path === "/chercheur";

                return (
                  <a
                    className={`space-card space-card-${space.accent}`}
                    key={space.path}
                    href={space.path}
                  >
                    <div className="space-card-top">
                      <span className="space-icon" aria-hidden="true">
                        {isResearcherSpace ? (
                          <svg viewBox="0 0 24 24" fill="none">
                            <path d="M9 3h4m-2 0v5l5 5a4 4 0 0 1-3 7H7a3 3 0 0 1-2-5l5-5V8" />
                            <path d="M8 16h8M15 5l3 3m-2-5 3 3" />
                          </svg>
                        ) : (
                          <svg viewBox="0 0 24 24" fill="none">
                            <circle cx="9" cy="8" r="3" />
                            <path d="M3 20v-1a6 6 0 0 1 12 0v1M16 5a3 3 0 0 1 0 6m2 3a5 5 0 0 1 3 5v1" />
                          </svg>
                        )}
                      </span>
                      <span className="space-badge">
                        <svg viewBox="0 0 16 16" aria-hidden="true">
                          <path d="M8 1.5 13 3v4.3c0 3-2.1 5.6-5 7.2-2.9-1.6-5-4.2-5-7.2V3l5-1.5Z" />
                          <path d="m5.8 7.8 1.5 1.5 3-3.1" />
                        </svg>
                        Accès autorisé
                      </span>
                    </div>

                    <p className="space-category">{space.category}</p>
                    <h2 className="space-title">{space.title}</h2>
                    <span className="space-action">
                      Accéder à l’espace
                      <span aria-hidden="true">→</span>
                    </span>
                  </a>
                );
              })}
            </div>
            <p className="security-note">
              Chaque service vérifie les autorisations lors de l’accès.
            </p>
          </>
        )}
      </section>
    </main>
  );
}

