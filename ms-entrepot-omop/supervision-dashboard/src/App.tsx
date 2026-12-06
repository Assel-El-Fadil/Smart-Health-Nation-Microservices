import { useCallback, useEffect, useState } from "react";
import {
  ApiError,
  fetchIndicateurs,
  fetchSources,
  triggerCollecte,
} from "./api/client";
import brandLogo from "./assets/smart-health-nation-logo.png";
import { HistoriqueModal } from "./components/HistoriqueModal";
import { IndicateurCard } from "./components/IndicateurCard";
import type {
  ElementIndicateur,
  SourceEtat,
  SourceIndicateurs,
} from "./types/supervision";

const THEME_KEY = "shn-theme";
type Theme = "light" | "dark";

function getInitialTheme(): Theme {
  const saved = window.localStorage.getItem(THEME_KEY);
  if (saved === "light" || saved === "dark") return saved;
  return window.matchMedia("(prefers-color-scheme: dark)").matches ? "dark" : "light";
}

function formaterDate(iso: string | null | undefined): string {
  if (!iso) return "—";
  const d = new Date(iso);
  return Number.isNaN(d.getTime()) ? iso : d.toLocaleString("fr-FR");
}

export default function App() {
  const [theme, setTheme] = useState<Theme>(getInitialTheme);
  const [sources, setSources] = useState<SourceEtat[]>([]);
  const [indicateurs, setIndicateurs] = useState<SourceIndicateurs[]>([]);
  const [loading, setLoading] = useState(true);
  const [collecting, setCollecting] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [infoMsg, setInfoMsg] = useState<string | null>(null);
  const [selectedSource, setSelectedSource] = useState<string | null>(null);
  const [selection, setSelection] = useState<{
    source: string;
    element: ElementIndicateur;
  } | null>(null);

  useEffect(() => {
    document.documentElement.setAttribute("data-theme", theme);
    window.localStorage.setItem(THEME_KEY, theme);
  }, [theme]);

  const chargerDonnees = useCallback(async () => {
    setError(null);
    try {
      const [srcs, inds] = await Promise.all([fetchSources(), fetchIndicateurs()]);
      setSources(srcs);
      setIndicateurs(inds);
      setSelectedSource((prev) => {
        if (prev === "__all__") return prev;
        if (prev && inds.some((g) => g.source === prev)) return prev;
        return inds[0]?.source ?? null;
      });
    } catch (err) {
      setError(
        err instanceof ApiError
          ? err.message
          : "Erreur inattendue lors du chargement des données.",
      );
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void chargerDonnees();
    const timer = window.setInterval(() => {
      void chargerDonnees();
    }, 60_000);
    return () => window.clearInterval(timer);
  }, [chargerDonnees]);

  const handleActualiser = async () => {
    setCollecting(true);
    setInfoMsg(null);
    setError(null);
    try {
      await triggerCollecte();
      setInfoMsg("Collecte terminée et données actualisées.");
      await chargerDonnees();
    } catch (err) {
      if (err instanceof ApiError && err.status === 409) {
        setInfoMsg("Une collecte est déjà en cours. Veuillez patienter quelques instants.");
      } else {
        setError(
          err instanceof ApiError
            ? err.message
            : "Échec du déclenchement de la collecte.",
        );
      }
    } finally {
      setCollecting(false);
    }
  };

  return (
    <div className="app-shell">
      <header className="top-bar">
        <div className="top-bar-inner">
          <div className="brand-group">
            <img
              src={brandLogo}
              alt="Logo Smart Health Nation – Maroc 2030"
              className="brand-logo"
            />
            <div>
              <h1 className="page-title">Supervision du système</h1>
              <p className="page-subtitle">
                Health Data Hub · Tableau de bord super administrateur
              </p>
            </div>
          </div>

          <div className="header-actions">
            <button
              type="button"
              className="btn btn-primary"
              onClick={() => void handleActualiser()}
              disabled={collecting}
            >
              {collecting ? "Collecte en cours…" : "Actualiser"}
            </button>
            <button
              type="button"
              className="btn btn-secondary"
              onClick={() => setTheme((t) => (t === "light" ? "dark" : "light"))}
              aria-label={
                theme === "light" ? "Activer le thème sombre" : "Activer le thème clair"
              }
            >
              {theme === "light" ? "Thème sombre" : "Thème clair"}
            </button>
          </div>
        </div>
      </header>

      <main className="main-content">
        {error && (
          <div className="alert-danger" role="alert">
            {error}
          </div>
        )}
        {infoMsg && (
          <div className="alert-info" role="status">
            {infoMsg}
          </div>
        )}

        <section className="section-block" aria-labelledby="titre-sources">
          <h2 id="titre-sources" className="section-title">
            État des sources
          </h2>
          {loading ? (
            <p className="status-msg">Chargement des sources…</p>
          ) : sources.length === 0 ? (
            <p className="status-msg">Aucune source collectée pour le moment.</p>
          ) : (
            <div className="sources-grid">
              {sources.map((src) => {
                const ok = src.statut === "joignable";
                return (
                  <article
                    key={src.source}
                    className={`source-card source-card-clickable ${
                      selectedSource === src.source ? "source-card-active" : ""
                    }`}
                    onClick={() => setSelectedSource(src.source)}
                    onKeyDown={(e) => {
                      if (e.key === "Enter" || e.key === " ") {
                        e.preventDefault();
                        setSelectedSource(src.source);
                      }
                    }}
                    tabIndex={0}
                    role="button"
                    aria-label={`Afficher les indicateurs de ${src.source}`}
                  >
                    <div className="source-card-head">
                      <h3 className="source-name">{src.source}</h3>
                      <span
                        className={`badge ${ok ? "badge-ok" : "badge-ko"}`}
                        aria-label={`Statut de ${src.source} : ${src.statut}`}
                      >
                        {src.statut}
                      </span>
                    </div>
                    <p className="source-meta">
                      Dernière collecte : {formaterDate(src.derniere_collecte)}
                    </p>
                    {src.nb_elements !== null && (
                      <p className="source-meta">Éléments : {src.nb_elements}</p>
                    )}
                    {!ok && src.derniere_erreur && (
                      <p className="source-error">
                        Erreur ({formaterDate(src.derniere_erreur.date)}) :{" "}
                        {src.derniere_erreur.erreur}
                      </p>
                    )}
                  </article>
                );
              })}
            </div>
          )}
        </section>

        <section className="section-block" aria-labelledby="titre-indicateurs">
          <h2 id="titre-indicateurs" className="section-title">
            Indicateurs
          </h2>
          {loading ? (
            <p className="status-msg">Chargement des indicateurs…</p>
          ) : indicateurs.length === 0 ? (
            <p className="status-msg">Aucun indicateur disponible.</p>
          ) : (
            <>
              <nav className="source-tabs" role="tablist" aria-label="Microservices">
                {indicateurs.map((grp) => {
                  const active = selectedSource === grp.source;
                  const ok = grp.statut === "joignable";
                  return (
                    <button
                      key={grp.source}
                      type="button"
                      role="tab"
                      aria-selected={active}
                      className={`source-tab ${active ? "source-tab-active" : ""}`}
                      onClick={() => setSelectedSource(grp.source)}
                    >
                      <span
                        className={`tab-dot ${ok ? "tab-dot-ok" : "tab-dot-ko"}`}
                        aria-hidden="true"
                      />
                      <span>{grp.source}</span>
                      <span className="tab-count">{grp.elements.length}</span>
                    </button>
                  );
                })}
                <button
                  type="button"
                  role="tab"
                  aria-selected={selectedSource === "__all__"}
                  className={`source-tab ${selectedSource === "__all__" ? "source-tab-active" : ""}`}
                  onClick={() => setSelectedSource("__all__")}
                >
                  <span>Toutes</span>
                </button>
              </nav>

              {(selectedSource === "__all__"
                ? indicateurs
                : indicateurs.filter((grp) => grp.source === selectedSource)
              ).map((grp) => (
                <div key={grp.source} className="source-section">
                  <div className="source-section-head">
                    <h3>{grp.source}</h3>
                    {grp.statut === "indisponible" && (
                      <span
                        className="badge badge-ko"
                        aria-label={`Avertissement : donnée du ${formaterDate(grp.collecte_le)}`}
                      >
                        donnée du {formaterDate(grp.collecte_le)}
                      </span>
                    )}
                  </div>
                  <div className="indicators-grid">
                    {grp.elements.map((el) => (
                      <IndicateurCard
                        key={`${grp.source}-${el.code}`}
                        source={grp.source}
                        element={el}
                        onSelect={(s, e) => setSelection({ source: s, element: e })}
                      />
                    ))}
                  </div>
                </div>
              ))}
            </>
          )}
        </section>
      </main>

      {selection && (
        <HistoriqueModal
          source={selection.source}
          element={selection.element}
          onClose={() => setSelection(null)}
        />
      )}
    </div>
  );
}
