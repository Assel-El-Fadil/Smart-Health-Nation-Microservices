import { NavLink, Outlet, useLocation } from "react-router-dom";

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

export default function Layout() {
  const isComite = useLocation().pathname.startsWith("/comite");
  const links = isComite ? comiteLinks : chercheurLinks;

  return (
    <div className="layout">
      <aside className="sidebar">
        <h1>{isComite ? "Espace Comité" : "Espace Chercheur"}</h1>
        <nav>
          {links.map((link) => (
            <NavLink key={link.to} to={link.to} end={link.end}>
              {link.label}
            </NavLink>
          ))}
        </nav>
      </aside>
      <main className="content">
        <Outlet />
      </main>
    </div>
  );
}
