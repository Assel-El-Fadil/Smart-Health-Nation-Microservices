// Espace Chercheur — liste « Mes projets » (Personne 1).
import { useMemo } from "react";
import { Link, useSearchParams } from "react-router-dom";
import { listerMesProjets } from "../../api/projets";
import PageBanner from "../../components/ui/PageBanner";
import StatutBadge from "../../components/ui/StatutBadge";
import { Chargement, ErreurNotice, Vide } from "../../components/ui/Etats";
import { formaterDate } from "../../components/ui/format";
import { useApi } from "../../hooks/useApi";
import type { ProjetResume, StatutProjet } from "../../types/projet";

const STATUTS_VALIDES: StatutProjet[] = ["SOUMIS", "EN_EVALUATION", "ACCEPTE", "REFUSE"];

const FILTRES: { label: string; statut: StatutProjet | null }[] = [
  { label: "Tous", statut: null },
  { label: "Soumis", statut: "SOUMIS" },
  { label: "En évaluation", statut: "EN_EVALUATION" },
  { label: "Acceptés", statut: "ACCEPTE" },
  { label: "Refusés", statut: "REFUSE" },
];

const TAILLE_PAGE = 5;

function lireFiltre(brut: string | null): StatutProjet | null {
  return brut && STATUTS_VALIDES.includes(brut as StatutProjet) ? (brut as StatutProjet) : null;
}

function lirePage(brut: string | null): number {
  const page = Number(brut);
  return Number.isInteger(page) && page > 0 ? page : 1;
}

export default function SuiviProjetsPage() {
  const [params, setParams] = useSearchParams();
  const statut = lireFiltre(params.get("statut"));
  const page = lirePage(params.get("page"));
  const { etat, recharger } = useApi(() => listerMesProjets(), []);

  const projets = etat.statut === "ok" ? etat.donnees : [];
  const filtres = useMemo(
    () => (statut ? projets.filter((projet) => projet.statut === statut) : projets),
    [projets, statut],
  );

  const totalPages = Math.max(1, Math.ceil(filtres.length / TAILLE_PAGE));
  const pageCourante = Math.min(page, totalPages);
  const visibles = filtres.slice((pageCourante - 1) * TAILLE_PAGE, pageCourante * TAILLE_PAGE);

  function choisirFiltre(nouveau: StatutProjet | null) {
    const suivants = new URLSearchParams();
    if (nouveau) suivants.set("statut", nouveau);
    setParams(suivants);
  }

  function changerPage(nouvelle: number) {
    const suivants = new URLSearchParams(params);
    if (nouvelle <= 1) suivants.delete("page");
    else suivants.set("page", String(nouvelle));
    setParams(suivants);
  }

  return (
    <>
      <PageBanner
        surtitre="Espace Chercheur"
        titre="Mes projets"
        description="Vos projets de recherche, du plus récent au plus ancien. Ouvrez un projet pour consulter son périmètre et la décision du comité."
      />

      <div className="page-section">
        <div className="card list-card">
          <div className="list-toolbar">
            <div className="filter-chips" role="group" aria-label="Filtrer par statut">
              {FILTRES.map((filtre) => (
                <button
                  key={filtre.label}
                  type="button"
                  className="filter-chip"
                  aria-pressed={filtre.statut === statut}
                  onClick={() => choisirFiltre(filtre.statut)}
                >
                  {filtre.label}
                </button>
              ))}
            </div>
          </div>

          {etat.statut === "chargement" && <Chargement message="Chargement de vos projets…" />}

          {etat.statut === "erreur" && <ErreurNotice erreur={etat.erreur} onReessayer={recharger} />}

          {etat.statut === "ok" && (
            <TableauProjets
              projets={projets}
              visibles={visibles}
              statutFiltre={statut}
              page={pageCourante}
              totalPages={totalPages}
              onChangerPage={changerPage}
            />
          )}
        </div>
      </div>
    </>
  );
}

interface TableauProjetsProps {
  projets: ProjetResume[];
  visibles: ProjetResume[];
  statutFiltre: StatutProjet | null;
  page: number;
  totalPages: number;
  onChangerPage: (page: number) => void;
}

function TableauProjets({ projets, visibles, statutFiltre, page, totalPages, onChangerPage }: TableauProjetsProps) {
  if (projets.length === 0) {
    return (
      <Vide titre="Aucun projet">
        <span>Vous n’avez encore déposé aucun projet de recherche.</span>
        <Link className="btn btn-primary notice-action" to="/chercheur/projets/nouveau">
          Déposer un projet
        </Link>
      </Vide>
    );
  }

  if (visibles.length === 0) {
    return (
      <Vide titre="Aucun projet">
        Aucun projet ne correspond à ce statut.
      </Vide>
    );
  }

  return (
    <>
      <p className="list-count" role="status">
        {projets.length} projet{projets.length > 1 ? "s" : ""}
        {statutFiltre ? " au total" : ""}
      </p>
      <div className="table-wrapper">
        <table className="data-table">
          <caption className="sr-only">Mes projets de recherche</caption>
          <thead>
            <tr>
              <th scope="col">Projet</th>
              <th scope="col">Dépôt</th>
              <th scope="col">Statut</th>
              <th scope="col">
                <span className="sr-only">Action</span>
              </th>
            </tr>
          </thead>
          <tbody>
            {visibles.map((projet) => (
              <tr key={projet.id}>
                <td>
                  <Link className="table-link" to={`/chercheur/projets/${projet.id}`}>
                    {projet.titre}
                  </Link>
                  <span className="table-sub">Projet n° {projet.id}</span>
                </td>
                <td>
                  <time dateTime={projet.dateSoumission}>{formaterDate(projet.dateSoumission)}</time>
                </td>
                <td>
                  <StatutBadge statut={projet.statut} />
                </td>
                <td className="table-action">
                  <Link
                    className="btn btn-secondary btn-sm"
                    to={`/chercheur/projets/${projet.id}`}
                    aria-label={`Consulter : ${projet.titre}`}
                  >
                    Consulter
                  </Link>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      {totalPages > 1 && (
        <nav className="pagination" aria-label="Pagination des projets">
          <span className="pagination-info">
            Page {page} sur {totalPages}
          </span>
          <div className="pagination-controls">
            <button
              className="btn btn-secondary btn-sm"
              type="button"
              disabled={page <= 1}
              onClick={() => onChangerPage(page - 1)}
            >
              Précédent
            </button>
            <button
              className="btn btn-secondary btn-sm"
              type="button"
              disabled={page >= totalPages}
              onClick={() => onChangerPage(page + 1)}
            >
              Suivant
            </button>
          </div>
        </nav>
      )}
    </>
  );
}
