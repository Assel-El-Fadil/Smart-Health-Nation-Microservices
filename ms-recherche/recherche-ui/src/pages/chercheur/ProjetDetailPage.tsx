// Espace Chercheur — détail d'un projet (Personne 1).
import { Link, useParams } from "react-router-dom";
import { ApiError } from "../../api/client";
import { getProjet } from "../../api/projets";
import PageBanner from "../../components/ui/PageBanner";
import StatutBadge from "../../components/ui/StatutBadge";
import { Chargement, ErreurNotice } from "../../components/ui/Etats";
import { formaterDate, formaterDateHeure } from "../../components/ui/format";
import { useApi } from "../../hooks/useApi";
import type { PerimetreRecherche } from "../../types/perimetre";
import type { ProjetDetail } from "../../types/projet";

/** Identifiant de projet lu dans l'URL ; une valeur invalide donne une erreur 404 lisible. */
function lireId(brut: string | undefined): number {
  const id = Number(brut);
  if (!Number.isInteger(id) || id <= 0) {
    throw new ApiError(404, "Projet introuvable");
  }
  return id;
}

export default function ProjetDetailPage() {
  const { id } = useParams();
  const { etat, recharger } = useApi(async () => getProjet(lireId(id)), [id]);

  if (etat.statut === "chargement") {
    return (
      <div className="page-section">
        <Chargement message="Chargement du projet…" />
      </div>
    );
  }

  if (etat.statut === "erreur") {
    return (
      <div className="page-section">
        <LienRetour />
        <ErreurNotice erreur={etat.erreur} onReessayer={recharger} />
      </div>
    );
  }

  return <Detail projet={etat.donnees} />;
}

function LienRetour() {
  return (
    <Link className="back-link" to="/chercheur/projets">
      <span aria-hidden="true">←</span> Retour à mes projets
    </Link>
  );
}

function Detail({ projet }: { projet: ProjetDetail }) {
  return (
    <>
      <PageBanner
        surtitre={`Projet n° ${projet.id}`}
        titre={projet.titre}
        description={
          <>
            Déposé le {formaterDate(projet.dateSoumission)} · <StatutBadge statut={projet.statut} />
          </>
        }
      />

      <div className="page-section">
        <LienRetour />

        <div className="detail-grid">
          <div className="detail-main">
            <section className="card" aria-labelledby="presentation-heading">
              <h2 className="card-title" id="presentation-heading">
                Présentation du projet
              </h2>
              <h3 className="detail-label">Description</h3>
              <p className="detail-text">{projet.description}</p>
              <h3 className="detail-label">Objectif</h3>
              <p className="detail-text">{projet.objectif || <em className="detail-empty">Non précisé</em>}</p>
            </section>

            <section className="card" aria-labelledby="perimetre-heading">
              <h2 className="card-title" id="perimetre-heading">
                Périmètre de recherche
              </h2>
              {projet.perimetre ? (
                <PerimetreAffiche perimetre={projet.perimetre} />
              ) : (
                <p className="detail-text detail-empty">Périmètre non précisé.</p>
              )}
            </section>

            <section className="card" aria-labelledby="justification-heading">
              <h2 className="card-title" id="justification-heading">
                Justification du périmètre
              </h2>
              <p className="detail-text">
                {projet.perimetre?.justification || <em className="detail-empty">Non précisée</em>}
              </p>
            </section>

            <section className="card" aria-labelledby="decision-heading">
              <h2 className="card-title" id="decision-heading">
                Décision du comité
              </h2>
              {projet.decision ? (
                <div className={`timeline-item timeline-${projet.decision.decision.toLowerCase()}`}>
                  <div className="timeline-head">
                    <StatutBadge statut={projet.decision.decision} />
                    <time dateTime={projet.decision.dateDecision}>
                      {formaterDateHeure(projet.decision.dateDecision)}
                    </time>
                  </div>
                  <p className="timeline-meta">Par {projet.decision.membreComiteId}</p>
                  {projet.decision.commentaire && (
                    <blockquote className="timeline-comment">{projet.decision.commentaire}</blockquote>
                  )}
                </div>
              ) : (
                <p className="detail-text detail-empty">En attente de décision.</p>
              )}
            </section>
          </div>

          <aside className="detail-aside" aria-label="Informations du projet">
            <section className="card">
              <h2 className="card-title">Informations</h2>
              <dl className="info-list">
                <div>
                  <dt>Statut</dt>
                  <dd>
                    <StatutBadge statut={projet.statut} />
                  </dd>
                </div>
                <div>
                  <dt>Déposé le</dt>
                  <dd>{formaterDate(projet.dateSoumission)}</dd>
                </div>
                <div>
                  <dt>Dernière mise à jour</dt>
                  <dd>{formaterDateHeure(projet.dateMiseAJour)}</dd>
                </div>
              </dl>
            </section>
          </aside>
        </div>
      </div>
    </>
  );
}

function Codes({ valeurs }: { valeurs: string[] }) {
  if (valeurs.length === 0) return <em className="detail-empty">Aucun</em>;
  return (
    <ul className="tag-list">
      {valeurs.map((code) => (
        <li key={code} className="tag">
          <span>{code}</span>
        </li>
      ))}
    </ul>
  );
}

function PerimetreAffiche({ perimetre }: { perimetre: PerimetreRecherche }) {
  return (
    <dl className="info-list">
      <div>
        <dt>Régions</dt>
        <dd>{perimetre.regions.join(", ") || "—"}</dd>
      </div>
      <div>
        <dt>Période</dt>
        <dd>
          du {formaterDate(perimetre.dateDebut)} au {formaterDate(perimetre.dateFin)}
        </dd>
      </div>
      <div>
        <dt>Sexe</dt>
        <dd>{perimetre.sexes.length > 0 ? perimetre.sexes.join(", ") : "Tous"}</dd>
      </div>
      <div>
        <dt>Tranches d’âge</dt>
        <dd>{perimetre.tranchesAge.length > 0 ? perimetre.tranchesAge.join(", ") : "Toutes"}</dd>
      </div>
      <div>
        <dt>Diagnostics (SNOMED)</dt>
        <dd>
          <Codes valeurs={perimetre.diagnostics} />
        </dd>
      </div>
      <div>
        <dt>Mesures (LOINC)</dt>
        <dd>
          <Codes valeurs={perimetre.mesures} />
        </dd>
      </div>
      <div>
        <dt>Médicaments (RxNorm)</dt>
        <dd>
          <Codes valeurs={perimetre.medicaments} />
        </dd>
      </div>
      <div>
        <dt>Domaines de données</dt>
        <dd>{perimetre.domaines.join(", ") || "—"}</dd>
      </div>
    </dl>
  );
}
