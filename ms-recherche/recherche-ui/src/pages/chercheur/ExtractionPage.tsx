import { useState, type FormEvent } from "react";
import { ApiError } from "../../api/client";
import { getAuthorizedExtraction, type ExtractionResult } from "../../api/cohortes";
import PageBanner from "../../components/ui/PageBanner";
import { Chargement, ErreurNotice } from "../../components/ui/Etats";

export default function ExtractionPage() {
  const [projectIdInput, setProjectIdInput] = useState("");
  const [error, setError] = useState<Error | null>(null);
  const [result, setResult] = useState<ExtractionResult | null>(null);
  const [state, setState] = useState<"idle" | "loading" | "ready" | "error">("idle");

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const projectId = Number(projectIdInput);
    if (!Number.isSafeInteger(projectId) || projectId <= 0) return;
    setResult(null);
    setError(null);
    setState("loading");
    try {
      setResult(await getAuthorizedExtraction(projectId));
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
        titre="Extraction de données"
        description="Consultez les résultats autorisés d'un projet accepté. Les restrictions de confidentialité sont appliquées par le serveur."
      />

      <div className="page-section">

        {/* Formulaire */}
        <div className="card">
          <form onSubmit={handleSubmit} style={{ display: "flex", gap: "1rem", alignItems: "flex-end", flexWrap: "wrap" }}>
            <div className="form-field" style={{ flex: 1, minWidth: "14rem" }}>
              <label htmlFor="extract-project">Identifiant du projet accepté</label>
              <input
                id="extract-project"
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
              {state === "loading" ? "Vérification…" : "Consulter l'extraction"}
            </button>
          </form>
          <p className="form-hint" style={{ marginTop: "0.75rem" }}>
            Entrez l'identifiant d'un projet accepté pour vérifier vos droits et afficher les résultats disponibles.
          </p>
        </div>

        {/* États */}
        {state === "idle" && (
          <div className="notice" role="status">
            <h2>Consultez les résultats autorisés</h2>
            <p>Entrez l'identifiant d'un projet accepté pour vérifier vos droits et afficher les résultats disponibles.</p>
          </div>
        )}

        {state === "loading" && <Chargement message="Vérification des droits et de la disponibilité…" />}

        {state === "error" && error && (
          <ErreurNotice erreur={error} onReessayer={() => setState("idle")} />
        )}

        {state === "ready" && result && (
          <>
            {/* Résumé */}
            <section className="home-section" style={{ marginTop: "1.5rem" }} aria-labelledby="extract-heading">
              <div className="section-heading">
                <div>
                  <span className="section-eyebrow">Projet n° {result.projectId}</span>
                  <h2 id="extract-heading">État : {result.status}</h2>
                  {result.generatedAt && (
                    <p>Généré le {new Intl.DateTimeFormat("fr-MA", { dateStyle: "medium", timeStyle: "short" }).format(new Date(result.generatedAt))}</p>
                  )}
                </div>
                {result.authorizedRecordCount !== null && (
                  <div className="stat-card stat-blue" style={{ flex: "0 0 auto", minWidth: "10rem", textAlign: "center" }}>
                    <strong className="stat-value">
                      {result.authorizedRecordCount < 10
                        ? "< 10"
                        : new Intl.NumberFormat("fr-MA").format(result.authorizedRecordCount)}
                    </strong>
                    <span className="stat-label">Effectif autorisé</span>
                  </div>
                )}
              </div>
            </section>

            {/* Résultats agrégés */}
            {result.aggregates.length > 0 && (
              <section className="home-section" style={{ marginTop: "1.5rem" }} aria-labelledby="aggregates-heading">
                <div className="section-heading">
                  <div>
                    <span className="section-eyebrow">Résultats</span>
                    <h2 id="aggregates-heading">Résultats agrégés autorisés</h2>
                  </div>
                </div>
                <dl style={{ display: "grid", gridTemplateColumns: "repeat(auto-fit, minmax(12rem, 1fr))", gap: "1rem", margin: 0 }}>
                  {result.aggregates.map((item) => (
                    <div key={item.label} className="stat-card">
                      <dt className="stat-label">{item.label}</dt>
                      <dd style={{ margin: 0, fontWeight: 700, fontSize: "var(--font-xl)", color: "var(--color-text)" }}>
                        {item.value === null || item.value < 10 ? "Masqué (< 10)" : new Intl.NumberFormat("fr-MA").format(item.value)}
                        {item.unit ? ` ${item.unit}` : ""}
                      </dd>
                    </div>
                  ))}
                </dl>
              </section>
            )}

            {/* Restrictions */}
            {result.restrictions.length > 0 && (
              <section className="home-section" style={{ marginTop: "1.5rem" }} aria-labelledby="restrictions-heading">
                <div className="section-heading">
                  <div>
                    <span className="section-eyebrow">Confidentialité</span>
                    <h2 id="restrictions-heading">Restrictions appliquées</h2>
                  </div>
                </div>
                <ul className="rules-list">
                  {result.restrictions.map((r) => <li key={r}>{r}</li>)}
                </ul>
              </section>
            )}
          </>
        )}
      </div>
    </>
  );
}
