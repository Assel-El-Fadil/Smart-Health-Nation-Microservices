import { useCallback, useEffect, useState } from "react";
import {
  ApiError,
  IS_DEMO_MODE,
  fetchIndicateurs,
  fetchSources,
  getQualityReports,
  getStats,
  triggerCollecte,
} from "./api/client";
import brandLogo from "./assets/smart-health-nation-logo.png";
import { HistoriqueModal } from "./components/HistoriqueModal";
import { IndicateurCard } from "./components/IndicateurCard";
import { QualitePanel } from "./components/QualitePanel";
import { VolumesPanel } from "./components/VolumesPanel";
import type { QualityReportItem, StatsResponse } from "./types/quality";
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
  const [qualityItems, setQualityItems] = useState<QualityReportItem[]>([]);
  const [qualityLoading, setQualityLoading] = useState(true);
  const [qualityError, setQualityError] = useState<string | null>(null);
  const [statsData, setStatsData] = useState<StatsResponse | null>(null);
  const [statsLoading, setStatsLoading] = useState(true);
  const [statsError, setStatsError] = useState<string | null>(null);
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
    setQualityError(null);
    setStatsError(null);

    const [supRes, qualRes, statsRes] = await Promise.allSettled([
      Promise.all([fetchSources(), fetchIndicateurs()]),
      getQualityReports(),
      getStats(),
    ]);

    if (supRes.status === "fulfilled") {
      const [srcs, inds] = supRes.value;
      setSources(srcs);
      setIndicateurs(inds);
      setSelectedSource((prev) => {
        if (prev === "__all__" || prev === "__qualite__") return prev;
        if (prev && inds.some((g) => g.source === prev)) return prev;
        return inds[0]?.source ?? "__qualite__";
      });
    } else {
      const err = supRes.reason;
      setError(
        err instanceof ApiError
          ? err.message
          : "Erreur inattendue lors du chargement des données.",
      );
    }
    setLoading(false);

    if (qualRes.status === "fulfilled") {
      setQualityItems(qualRes.value);
    } else {
      const err = qualRes.reason;
      setQualityError(
        err instanceof ApiError
          ? err.message
          : "Erreur lors du chargement des rapports de qualité.",
      );
    }
    setQualityLoading(false);

    if (statsRes.status === "fulfilled") {
      setStatsData(statsRes.value);
    } else {
      const err = statsRes.reason;
      setStatsError(
        err instanceof ApiError
          ? err.message
          : "Erreur lors du chargement des volumes par région.",
      );
    }
    setStatsLoading(false);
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
        {IS_DEMO_MODE && (
          <div className="alert-demo" role="status">
            Mode démonstration : données fictives
          </div>
        )}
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
          {loading && qualityLoading ? (
            <p className="status-msg">Chargement des indicateurs…</p>
          ) : (
            <>
              <nav className="source-tabs" role="tablist" aria-label="Microservices et qualité">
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
                {indicateurs.length > 0 && (
                  <button
                    type="button"
                    role="tab"
                    aria-selected={selectedSource === "__all__"}
                    className={`source-tab ${selectedSource === "__all__" ? "source-tab-active" : ""}`}
                    onClick={() => setSelectedSource("__all__")}
                  >
                    <span>Toutes</span>
                  </button>
                )}
                <button
                  type="button"
                  role="tab"
                  aria-selected={selectedSource === "__qualite__"}
                  className={`source-tab ${selectedSource === "__qualite__" ? "source-tab-active" : ""}`}
                  onClick={() => setSelectedSource("__qualite__")}
                >
                  <span>Qualité des données</span>
                  {qualityItems.length > 0 && (
                    <span className="tab-count">{qualityItems.length}</span>
                  )}
                </button>
              </nav>

              {selectedSource === "__qualite__" ? (
                <QualitePanel
                  items={qualityItems}
                  loading={qualityLoading}
                  error={qualityError}
                  hideTitle
                />
              ) : indicateurs.length === 0 ? (
                <p className="status-msg">Aucun indicateur disponible.</p>
              ) : (
                (selectedSource === "__all__"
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
                ))
              )}
            </>
          )}
        </section>

        <VolumesPanel
          stats={statsData}
          loading={statsLoading}
          error={statsError}
        />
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
