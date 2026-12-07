import { useState, type FormEvent } from "react";
import { ApiError } from "../../api/client";
import { searchRegistry, type RegistryResult } from "../../api/cohortes";
import PageBanner from "../../components/ui/PageBanner";
import { Chargement, ErreurNotice } from "../../components/ui/Etats";

export default function RegistresPage() {
  const [query, setQuery] = useState("");
  const [result, setResult] = useState<RegistryResult | null>(null);
  const [state, setState] = useState<"idle" | "loading" | "ready" | "empty" | "error">("idle");
  const [error, setError] = useState<Error | null>(null);

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const pathology = query.trim();
    if (!pathology) return;
    setResult(null);
    setError(null);
    setState("loading");
    try {
      setResult(await searchRegistry(pathology));
      setState("ready");
    } catch (cause) {
      if (cause instanceof ApiError && cause.status === 404) {
        setState("empty");
        return;
      }
      setError(cause instanceof Error ? cause : new Error("Erreur inconnue"));
      setState("error");
    }
  }

  return (
    <>
      <PageBanner
        surtitre="Espace Chercheur"
        titre="Registres de pathologies"
        description="Recherchez un registre et consultez les informations agrégées mises à disposition."
      />

      <div className="page-section">

        {/* Formulaire */}
        <div className="card">
          <form onSubmit={handleSubmit} style={{ display: "flex", gap: "1rem", alignItems: "flex-end", flexWrap: "wrap" }}>
            <div className="form-field" style={{ flex: 1, minWidth: "14rem" }}>
              <label htmlFor="registry-query">Pathologie</label>
              <input
                id="registry-query"
                type="search"
                value={query}
                onChange={(e) => setQuery(e.target.value)}
                placeholder="Ex. diabète de type 2"
                autoComplete="off"
                required
              />
            </div>
            <button
              className="btn btn-primary"
              type="submit"
              disabled={!query.trim() || state === "loading"}
            >
              {state === "loading" ? "Recherche…" : "Rechercher"}
            </button>
          </form>
        </div>

        {/* États */}
        {state === "idle" && (
          <div className="notice" role="status">
            <h2>Recherchez un registre de pathologie</h2>
            <p>Saisissez un nom de pathologie pour consulter les informations agrégées mises à disposition.</p>
          </div>
        )}

        {state === "loading" && <Chargement message="Recherche dans les registres…" />}

        {state === "empty" && (
          <div className="notice" role="status">
            <h2>Aucun résultat</h2>
            <p>Aucun registre trouvé pour « {query.trim()} ».</p>
          </div>
        )}

        {state === "error" && error && (
          <ErreurNotice erreur={error} onReessayer={() => setState("idle")} />
        )}

        {/* Résultat */}
        {state === "ready" && result && (
          <section className="home-section" style={{ marginTop: "1.5rem" }} aria-labelledby="registry-heading">
            <div className="section-heading">
              <div>
                <span className="section-eyebrow">Registre de pathologie</span>
                <h2 id="registry-heading">{result.libelle}</h2>
                <p>{result.pathologie}</p>
                {result.description && (
                  <p style={{ color: "var(--color-text-secondary)", lineHeight: 1.6 }}>{result.description}</p>
                )}
              </div>
            </div>

            <h3 style={{ fontSize: "var(--font-base)", fontWeight: 700, marginBottom: "1rem" }}>
              Indicateurs agrégés
            </h3>

            {result.indicators.length === 0 ? (
              <p className="form-hint">Aucun indicateur agrégé disponible pour ce registre.</p>
            ) : (
              <dl style={{ display: "grid", gridTemplateColumns: "repeat(auto-fit, minmax(12rem, 1fr))", gap: "1rem", margin: 0 }}>
                {result.indicators.map((item) => (
                  <div key={item.label} className="stat-card">
                    <dt className="stat-label">{item.label}</dt>
                    <dd style={{ margin: 0, fontWeight: 700, fontSize: "var(--font-xl)", color: "var(--color-text)" }}>
                      {item.value === null || item.value < 10 ? "Masqué (< 10)" : new Intl.NumberFormat("fr-MA").format(item.value)}
                      {item.unit ? ` ${item.unit}` : ""}
                    </dd>
                  </div>
                ))}
              </dl>
            )}
          </section>
        )}
      </div>
    </>
  );
}
