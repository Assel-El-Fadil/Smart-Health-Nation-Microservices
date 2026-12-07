import { useMemo, useState, type FormEvent } from "react";
import { ApiError } from "../../api/client";
import { getCohortStats, type CohortStats } from "../../api/cohortes";
import PageBanner from "../../components/ui/PageBanner";
import { Chargement, ErreurNotice, Vide } from "../../components/ui/Etats";

function formatEffectif(value: number | null): string {
  if (value === null || value < 10) return "Masqué (< 10)";
  return new Intl.NumberFormat("fr-MA").format(value);
}

export default function CohortesPage() {
  const [projectIdInput, setProjectIdInput] = useState("");
  const [stats, setStats] = useState<CohortStats | null>(null);
  const [state, setState] = useState<"idle" | "loading" | "ready" | "error">("idle");
  const [error, setError] = useState<Error | null>(null);

  const chartMaximum = useMemo(
    () =>
      Math.max(
        1,
        ...((stats?.byRegion ?? [])
          .map(({ count }) => count)
          .filter((c): c is number => c !== null && c >= 10)),
      ),
    [stats],
  );

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const projectId = Number(projectIdInput);
    if (!Number.isSafeInteger(projectId) || projectId <= 0) return;
    setStats(null);
    setError(null);
    setState("loading");
    try {
      setStats(await getCohortStats(projectId));
      setState("ready");
    } catch (cause) {
      setError(cause instanceof Error ? cause : new Error("Erreur inconnue"));
      setState("error");
    }
  }

  return (
    <>
      <PageBanner
        surtitre="Espace Chercheur"
        titre="Cohortes et statistiques"
        description="Consultez les effectifs agrégés d'un projet accepté. Les effectifs inférieurs à 10 sont masqués."
      />

      <div className="page-section">

        {/* Formulaire de recherche */}
        <div className="card">
          <form onSubmit={handleSubmit} style={{ display: "flex", gap: "1rem", alignItems: "flex-end", flexWrap: "wrap" }}>
            <div className="form-field" style={{ flex: 1, minWidth: "14rem" }}>
              <label htmlFor="cohort-project">Identifiant du projet</label>
              <input
                id="cohort-project"
                type="number"
                min="1"
                step="1"
                value={projectIdInput}
                onChange={(e) => setProjectIdInput(e.target.value)}
                placeholder="Saisissez l'identifiant du projet"
                required
              />
            </div>
            <button
              className="btn btn-primary"
              type="submit"
              disabled={state === "loading" || !Number.isSafeInteger(Number(projectIdInput)) || Number(projectIdInput) <= 0}
            >
              {state === "loading" ? "Actualisation…" : "Actualiser"}
            </button>
          </form>
        </div>

        {/* États */}
        {state === "idle" && (
          <div className="notice" role="status">
            <h2>Votre aperçu de cohorte apparaîtra ici</h2>
            <p>Entrez l'identifiant d'un projet accepté pour consulter les effectifs agrégés auxquels vous avez accès.</p>
          </div>
        )}

        {state === "loading" && <Chargement message="Chargement des statistiques…" />}

        {state === "error" && error && (
          <ErreurNotice erreur={error} onReessayer={() => setState("idle")} />
        )}

        {state === "ready" && stats && (
          <>
            {/* KPI */}
            <ul className="stats-grid" style={{ marginTop: "1.5rem" }}>
              <li>
                <div className="stat-card stat-blue">
                  <strong className="stat-value">{formatEffectif(stats.patientCount)}</strong>
                  <span className="stat-label">Patients de la cohorte</span>
                </div>
              </li>
              <li>
                <div className="stat-card stat-turquoise">
                  <strong className="stat-value">{stats.byRegion.length}</strong>
                  <span className="stat-label">Régions</span>
                </div>
              </li>
              <li>
                <div className="stat-card">
                  <strong className="stat-value">{stats.aggregates.length}</strong>
                  <span className="stat-label">Indicateurs agrégés</span>
                </div>
              </li>
            </ul>

            {/* Répartition régionale */}
            <section className="home-section" aria-labelledby="regions-heading" style={{ marginTop: "1.5rem" }}>
              <div className="section-heading">
                <div>
                  <span className="section-eyebrow">Données régionales</span>
                  <h2 id="regions-heading">Répartition des effectifs par région</h2>
                  <p>Les groupes de moins de 10 personnes ne sont pas représentés.</p>
                </div>
                {stats.updatedAt && (
                  <time className="pending-date" dateTime={stats.updatedAt}>
                    Mis à jour le {new Intl.DateTimeFormat("fr-MA", { dateStyle: "medium" }).format(new Date(stats.updatedAt))}
                  </time>
                )}
              </div>

              {stats.byRegion.length === 0 ? (
                <Vide titre="Aucune répartition disponible" />
              ) : (
                <ul style={{ display: "grid", gap: "0.75rem", margin: 0, padding: 0, listStyle: "none" }}>
                  {stats.byRegion.map(({ region, count }) => (
                    <li key={region} style={{ display: "grid", gridTemplateColumns: "10rem 1fr 8rem", alignItems: "center", gap: "1rem" }}>
                      <span style={{ fontSize: "var(--font-sm)", color: "var(--color-text-secondary)" }}>{region}</span>
                      <div style={{ height: "0.6rem", borderRadius: "999px", background: "var(--color-surface-muted)", overflow: "hidden" }}>
                        {count !== null && count >= 10 && (
                          <span style={{ display: "block", height: "100%", borderRadius: "inherit", background: "var(--color-blue)", width: `${Math.max(3, (count / chartMaximum) * 100)}%` }} />
                        )}
                      </div>
                      <strong style={{ textAlign: "right", fontSize: "var(--font-sm)" }}>{formatEffectif(count)}</strong>
                    </li>
                  ))}
                </ul>
              )}
            </section>

            {/* Indicateurs */}
            {stats.aggregates.length > 0 && (
              <section className="home-section" aria-labelledby="indicators-heading" style={{ marginTop: "1.5rem" }}>
                <div className="section-heading">
                  <div>
                    <span className="section-eyebrow">Données agrégées</span>
                    <h2 id="indicators-heading">Indicateurs agrégés</h2>
                  </div>
                </div>
                <dl style={{ display: "grid", gridTemplateColumns: "repeat(auto-fit, minmax(12rem, 1fr))", gap: "1rem", margin: 0 }}>
                  {stats.aggregates.map((item) => (
                    <div key={item.label} className="stat-card">
                      <dt className="stat-label">{item.label}</dt>
                      <dd style={{ margin: 0 }} className="stat-value" style={{ fontSize: "var(--font-xl)" }}>
                        {formatEffectif(item.value)}{item.unit ? ` ${item.unit}` : ""}
                      </dd>
                    </div>
                  ))}
                </dl>
              </section>
            )}
          </>
        )}
      </div>
    </>
  );
}
