import { type ReactNode } from "react";
import { NavLink, Outlet, useLocation } from "react-router-dom";
import brandLogo from "../../assets/smart-health-nation-logo.png";
import { getUtilisateur } from "../../auth/token";
import { MODE_DEMO } from "../../api/client";
import { useTheme } from "../../hooks/useTheme";

const chercheurLinks = [
  { to: "/chercheur", label: "Accueil", end: true, icon: "home" },
  { to: "/chercheur/projets/nouveau", label: "Déposer un projet", icon: "plus" },
  { to: "/chercheur/projets", label: "Mes projets", end: true, icon: "folder" },
  { to: "/chercheur/cohortes", label: "Cohortes", icon: "chart" },
  { to: "/chercheur/extraction", label: "Extraction", icon: "download" },
  { to: "/chercheur/registres", label: "Registres", icon: "search" },
  { to: "/chercheur/profil", label: "Mon profil", icon: "user" },
];

const comiteLinks = [
  { to: "/comite", label: "Accueil", end: true, icon: "home" },
  { to: "/comite/demandes", label: "Demandes", icon: "folder" },
];

const CASTING_URL = import.meta.env.VITE_CASTING_URL || "/";

const ICONS: Record<string, ReactNode> = {
  home: (
    <path d="M3 10.5 12 3l9 7.5V20a1 1 0 0 1-1 1h-5v-6H9v6H4a1 1 0 0 1-1-1z" />
  ),
  plus: (
    <>
      <path d="M12 5v14M5 12h14" />
    </>
  ),
  folder: (
    <path d="M3 7a2 2 0 0 1 2-2h4l2 2h8a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z" />
  ),
  chart: (
    <>
      <path d="M4 20V10M10 20V4M16 20v-7M22 20H2" />
    </>
  ),
  download: (
    <>
      <path d="M12 3v12m0 0 4-4m-4 4-4-4M4 21h16" />
    </>
  ),
  search: (
    <>
      <circle cx="11" cy="11" r="7" />
      <path d="m20 20-3.5-3.5" />
    </>
  ),
  user: (
    <>
      <circle cx="12" cy="8" r="4" />
      <path d="M4 20c0-4 3.6-7 8-7s8 3 8 7" />
    </>
  ),
};

function initiales(nom: string | null, email: string | null): string {
  if (nom) {
    return nom
      .replace(/^(dr\.?|pr\.?)\s+/i, "")
      .split(/\s+/)
      .slice(0, 2)
      .map((partie) => partie.charAt(0))
      .join("")
      .toUpperCase();
  }
  return email?.charAt(0).toUpperCase() ?? "U";
}

/** En-tête commun + sidebar de navigation (charte espace Chercheur / Comité). */
export default function Layout() {
  const isComite = useLocation().pathname.startsWith("/comite");
  const links = isComite ? comiteLinks : chercheurLinks;
  const spaceLabel = isComite ? "Espace Comité de recherche" : "Espace Chercheur";
  const { theme, basculer } = useTheme();
  const { nom, email } = getUtilisateur();
  const affichage = nom ?? email ?? "Utilisateur connecté";

  return (
    <div className={`portal-page ${isComite ? "espace-comite" : "espace-chercheur"}`}>
      <header className="topbar">
        <div className="topbar-content">
          <a className="header-brand" href={CASTING_URL} title="Retour au choix des espaces">
            <img className="brand-logo" src={brandLogo} alt="Maroc Smart Health Nation" />
            <div className="brand-copy">
              <span>Plateforme hospitalière nationale · Maroc 2030</span>
            </div>
          </a>

          <div className="header-controls">
            {MODE_DEMO && (
              <span className="demo-badge" title="Données simulées, sans backend">
                Mode démo
              </span>
            )}
            <span className="space-badge" title={spaceLabel}>
              <span className="space-badge-dot" aria-hidden="true" />
              {spaceLabel}
            </span>
            <a className="header-link" href={CASTING_URL}>
              <svg viewBox="0 0 24 24" aria-hidden="true">
                <path d="M4 4h7v7H4zM13 4h7v7h-7zM4 13h7v7H4zM13 13h7v7h-7z" />
              </svg>
              <span>Changer d’espace</span>
            </a>
            <button
              className="icon-button"
              type="button"
              aria-label={`Passer au thème ${theme === "light" ? "sombre" : "clair"}`}
              title={`Thème ${theme === "light" ? "sombre" : "clair"}`}
              onClick={basculer}
            >
              {theme === "light" ? (
                <svg viewBox="0 0 24 24" aria-hidden="true">
                  <path d="M20.2 15.1A8.3 8.3 0 0 1 8.9 3.8 8.5 8.5 0 1 0 20.2 15.1Z" />
                </svg>
              ) : (
                <svg viewBox="0 0 24 24" aria-hidden="true">
                  <circle cx="12" cy="12" r="4" />
                  <path d="M12 2v2m0 16v2M4.93 4.93l1.42 1.42m11.3 11.3 1.42 1.42M2 12h2m16 0h2M4.93 19.07l1.42-1.42m11.3-11.3 1.42-1.42" />
                </svg>
              )}
            </button>
            <div className="profile-trigger" aria-label={`Connecté : ${affichage}`}>
              <span className="profile-avatar" aria-hidden="true">
                {initiales(nom, email)}
              </span>
              <span className="profile-copy">
                <span className="profile-name">{affichage}</span>
                <span className="profile-caption">{spaceLabel}</span>
              </span>
            </div>
          </div>
        </div>
      </header>

      <div className="app-body">
        <nav className="sidebar" aria-label={`Navigation de l’espace ${isComite ? "Comité" : "Chercheur"}`}>
          <span className="sidebar-label">Navigation</span>
          <span className="sidebar-title">{spaceLabel}</span>
          <div className="sidebar-links">
            {links.map((link) => (
              <NavLink key={link.to} to={link.to} end={link.end}>
                <svg viewBox="0 0 24 24" aria-hidden="true">
                  {ICONS[link.icon]}
                </svg>
                <span>{link.label}</span>
              </NavLink>
            ))}
          </div>
        </nav>

        <main className="page-main">
          <Outlet />
        </main>
      </div>
    </div>
  );
}
