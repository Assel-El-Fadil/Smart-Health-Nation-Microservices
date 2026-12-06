import { NavLink, Outlet, useLocation } from "react-router-dom";
import brandLogo from "../../assets/smart-health-nation-logo.png";
import { getUtilisateur } from "../../auth/token";
import { MODE_DEMO } from "../../api/client";
import { useTheme } from "../../hooks/useTheme";

const chercheurLinks = [
  { to: "/chercheur", label: "Accueil", end: true },
  { to: "/chercheur/projets/nouveau", label: "Déposer un projet" },
  { to: "/chercheur/projets", label: "Mes projets", end: true },
  { to: "/chercheur/cohortes", label: "Cohortes" },
  { to: "/chercheur/extraction", label: "Extraction" },
  { to: "/chercheur/registres", label: "Registres" },
];

const comiteLinks = [
  { to: "/comite", label: "Accueil", end: true },
  { to: "/comite/demandes", label: "Demandes" },
];

const CASTING_URL = import.meta.env.VITE_CASTING_URL || "/";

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

/** En-tête commun (même charte que space-selector-ui) + navigation de l'espace. */
export default function Layout() {
  const isComite = useLocation().pathname.startsWith("/comite");
  const links = isComite ? comiteLinks : chercheurLinks;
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
                <span className="profile-caption">{isComite ? "Comité de recherche" : "Chercheur"}</span>
              </span>
            </div>
          </div>
        </div>

        <nav className="space-nav" aria-label={isComite ? "Navigation de l’espace Comité" : "Navigation de l’espace Chercheur"}>
          <span className="space-nav-title">{isComite ? "Espace Comité de recherche" : "Espace Chercheur"}</span>
          <div className="space-nav-links">
            {links.map((link) => (
              <NavLink key={link.to} to={link.to} end={link.end}>
                {link.label}
              </NavLink>
            ))}
          </div>
        </nav>
      </header>

      <main className="page-main">
        <Outlet />
      </main>
    </div>
  );
}
