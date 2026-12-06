// Espace Chercheur — dépôt d'un projet de recherche (Personne 1).
import { useState, type FormEvent } from "react";
import { Link, useNavigate } from "react-router-dom";
import { ApiError } from "../../api/client";
import { creerProjet } from "../../api/projets";
import PageBanner from "../../components/ui/PageBanner";
import {
  DOMAINES_PROPOSES,
  EXEMPLE_DIAGNOSTIC,
  EXEMPLE_MEDICAMENT,
  EXEMPLE_MESURE,
  REGIONS_PROPOSEES,
  SEXES_PROPOSES,
  TRANCHES_AGE_PROPOSEES,
  estCodeValide,
  type PerimetreRecherche,
} from "../../types/perimetre";

interface EtatFormulaire {
  titre: string;
  description: string;
  objectif: string;
  regions: string[];
  dateDebut: string;
  dateFin: string;
  sexes: string[];
  tranchesAge: string[];
  diagnostics: string[];
  mesures: string[];
  medicaments: string[];
  domaines: string[];
  justification: string;
}

function valider(etat: EtatFormulaire): Record<string, string> {
  const erreurs: Record<string, string> = {};
  if (!etat.titre.trim()) erreurs.titre = "Le titre est obligatoire.";
  if (!etat.description.trim()) erreurs.description = "La description est obligatoire.";
  if (etat.regions.length === 0) erreurs.regions = "Sélectionnez au moins une région.";
  if (!etat.dateDebut) erreurs.dateDebut = "La date de début est obligatoire.";
  if (!etat.dateFin) erreurs.dateFin = "La date de fin est obligatoire.";
  if (etat.dateDebut && etat.dateFin && etat.dateDebut > etat.dateFin) {
    erreurs.dateFin = "La date de fin doit être postérieure ou égale à la date de début.";
  }
  if (etat.domaines.length === 0) erreurs.domaines = "Sélectionnez au moins un domaine de données.";
  return erreurs;
}

export default function SoumissionProjetPage() {
  const navigate = useNavigate();

  const [etat, setEtat] = useState<EtatFormulaire>({
    titre: "",
    description: "",
    objectif: "",
    regions: [],
    dateDebut: "",
    dateFin: "",
    sexes: [],
    tranchesAge: [],
    diagnostics: [],
    mesures: [],
    medicaments: [],
    domaines: [],
    justification: "",
  });
  const [erreurs, setErreurs] = useState<Record<string, string>>({});
  const [envoi, setEnvoi] = useState(false);
  const [succes, setSucces] = useState(false);
  const [erreurApi, setErreurApi] = useState<string | null>(null);

  function modifier<K extends keyof EtatFormulaire>(champ: K, valeur: EtatFormulaire[K]) {
    setEtat((precedent) => ({ ...precedent, [champ]: valeur }));
  }

  async function envoyer(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const anomalies = valider(etat);
    setErreurs(anomalies);
    if (Object.keys(anomalies).length > 0) return;

    setEnvoi(true);
    setErreurApi(null);
    const perimetre: PerimetreRecherche = {
      regions: etat.regions,
      dateDebut: etat.dateDebut,
      dateFin: etat.dateFin,
      sexes: etat.sexes,
      tranchesAge: etat.tranchesAge,
      diagnostics: etat.diagnostics,
      mesures: etat.mesures,
      medicaments: etat.medicaments,
      domaines: etat.domaines,
      justification: etat.justification.trim(),
    };

    try {
      await creerProjet({
        titre: etat.titre.trim(),
        description: etat.description.trim(),
        objectif: etat.objectif.trim() || undefined,
        perimetre,
      });
      setSucces(true);
      window.setTimeout(() => navigate("/chercheur/projets"), 1500);
    } catch (cause) {
      setErreurApi(cause instanceof ApiError ? cause.message : "Une erreur est survenue. Réessayez.");
    } finally {
      setEnvoi(false);
    }
  }

  if (succes) {
    return (
      <>
        <PageBanner surtitre="Espace Chercheur" titre="Projet déposé" />
        <div className="page-section">
          <div className="notice notice-success notice-wide" role="status">
            <h2>Projet enregistré</h2>
            <p>
              Votre projet a été déposé au statut « Soumis ». Redirection vers « Mes projets »…
            </p>
            <Link className="btn btn-primary notice-action" to="/chercheur/projets">
              Voir mes projets
            </Link>
          </div>
        </div>
      </>
    );
  }

  return (
    <>
      <PageBanner
        surtitre="Espace Chercheur"
        titre="Déposer un projet"
        description="Décrivez votre projet et son périmètre de recherche. Le projet sera transmis au comité au statut « Soumis »."
      />

      <div className="page-section">
        <form className="decision-form" onSubmit={envoyer} noValidate>
          <section className="card">
            <h2 className="card-title">Informations générales</h2>

            <div className="form-field">
              <label htmlFor="titre">Titre</label>
              <input
                id="titre"
                type="text"
                value={etat.titre}
                onChange={(event) => modifier("titre", event.target.value)}
                aria-invalid={Boolean(erreurs.titre)}
                aria-describedby={erreurs.titre ? "titre-erreur" : undefined}
                disabled={envoi}
              />
              {erreurs.titre && (
                <span className="form-error" id="titre-erreur" role="alert">
                  {erreurs.titre}
                </span>
              )}
            </div>

            <div className="form-field">
              <label htmlFor="description">Description</label>
              <textarea
                id="description"
                rows={4}
                value={etat.description}
                onChange={(event) => modifier("description", event.target.value)}
                aria-invalid={Boolean(erreurs.description)}
                aria-describedby={erreurs.description ? "description-erreur" : undefined}
                disabled={envoi}
              />
              {erreurs.description && (
                <span className="form-error" id="description-erreur" role="alert">
                  {erreurs.description}
                </span>
              )}
            </div>

            <div className="form-field">
              <label htmlFor="objectif">Objectif</label>
              <textarea
                id="objectif"
                rows={3}
                value={etat.objectif}
                onChange={(event) => modifier("objectif", event.target.value)}
                disabled={envoi}
              />
            </div>
          </section>

          <section className="card">
            <h2 className="card-title">Périmètre de recherche</h2>
            <p className="form-hint">
              Le périmètre ne sera plus modifiable dès que le projet passe en évaluation.
            </p>

            <GroupeCases
              legende="Régions"
              options={REGIONS_PROPOSEES}
              valeurs={etat.regions}
              onChange={(valeurs) => modifier("regions", valeurs)}
              erreur={erreurs.regions}
              disabled={envoi}
            />

            <div className="field-row">
              <div className="form-field">
                <label htmlFor="date-debut">Date de début</label>
                <input
                  id="date-debut"
                  type="date"
                  value={etat.dateDebut}
                  max={etat.dateFin || undefined}
                  onChange={(event) => modifier("dateDebut", event.target.value)}
                  aria-invalid={Boolean(erreurs.dateDebut)}
                  disabled={envoi}
                />
                {erreurs.dateDebut && (
                  <span className="form-error" role="alert">
                    {erreurs.dateDebut}
                  </span>
                )}
              </div>
              <div className="form-field">
                <label htmlFor="date-fin">Date de fin</label>
                <input
                  id="date-fin"
                  type="date"
                  value={etat.dateFin}
                  min={etat.dateDebut || undefined}
                  onChange={(event) => modifier("dateFin", event.target.value)}
                  aria-invalid={Boolean(erreurs.dateFin)}
                  disabled={envoi}
                />
                {erreurs.dateFin && (
                  <span className="form-error" role="alert">
                    {erreurs.dateFin}
                  </span>
                )}
              </div>
            </div>

            <GroupeCases
              legende="Sexe"
              hint="Aucune case cochée = tous les sexes."
              options={SEXES_PROPOSES}
              valeurs={etat.sexes}
              onChange={(valeurs) => modifier("sexes", valeurs)}
              disabled={envoi}
            />

            <GroupeCases
              legende="Tranches d'âge"
              hint="Aucune case cochée = toutes les tranches d'âge."
              options={TRANCHES_AGE_PROPOSEES}
              valeurs={etat.tranchesAge}
              onChange={(valeurs) => modifier("tranchesAge", valeurs)}
              disabled={envoi}
            />

            <ChampCodes
              id="diagnostics"
              label="Diagnostics (SNOMED)"
              exemple={EXEMPLE_DIAGNOSTIC}
              valeurs={etat.diagnostics}
              onChange={(valeurs) => modifier("diagnostics", valeurs)}
              disabled={envoi}
            />
            <ChampCodes
              id="mesures"
              label="Mesures (LOINC)"
              exemple={EXEMPLE_MESURE}
              valeurs={etat.mesures}
              onChange={(valeurs) => modifier("mesures", valeurs)}
              disabled={envoi}
            />
            <ChampCodes
              id="medicaments"
              label="Médicaments (RxNorm)"
              exemple={EXEMPLE_MEDICAMENT}
              valeurs={etat.medicaments}
              onChange={(valeurs) => modifier("medicaments", valeurs)}
              disabled={envoi}
            />

            <GroupeCases
              legende="Domaines de données"
              options={DOMAINES_PROPOSES}
              valeurs={etat.domaines}
              onChange={(valeurs) => modifier("domaines", valeurs)}
              erreur={erreurs.domaines}
              disabled={envoi}
            />
          </section>

          <section className="card">
            <h2 className="card-title">Justification du périmètre</h2>
            <div className="form-field">
              <label htmlFor="justification">Justification</label>
              <textarea
                id="justification"
                rows={4}
                value={etat.justification}
                onChange={(event) => modifier("justification", event.target.value)}
                placeholder="Expliquez en quelques phrases pourquoi ce périmètre est nécessaire et proportionné à l'objectif."
                disabled={envoi}
              />
              <span className="form-hint">Ce texte est lu par le comité lors de l'évaluation.</span>
            </div>
          </section>

          {erreurApi && (
            <div className="notice notice-error notice-wide" role="alert">
              <h2>Envoi impossible</h2>
              <p>{erreurApi}</p>
            </div>
          )}

          <div className="form-actions">
            <Link className="btn btn-secondary" to="/chercheur/projets">
              Annuler
            </Link>
            <button className="btn btn-primary" type="submit" disabled={envoi}>
              {envoi ? "Envoi…" : "Envoyer"}
            </button>
          </div>
        </form>
      </div>
    </>
  );
}

interface GroupeCasesProps {
  legende: string;
  options: readonly string[];
  valeurs: string[];
  onChange: (valeurs: string[]) => void;
  erreur?: string;
  hint?: string;
  disabled?: boolean;
}

/** Groupe de cases à cocher (au moins une selon le champ ; vide = toutes pour sexe/âge). */
function GroupeCases({ legende, options, valeurs, onChange, erreur, hint, disabled }: GroupeCasesProps) {
  return (
    <fieldset className="form-field">
      <legend className="form-legend">{legende}</legend>
      {hint && <span className="form-hint">{hint}</span>}
      <div className="check-grid">
        {options.map((option) => (
          <label key={option} className="check-option">
            <input
              type="checkbox"
              checked={valeurs.includes(option)}
              disabled={disabled}
              onChange={() =>
                onChange(
                  valeurs.includes(option) ? valeurs.filter((valeur) => valeur !== option) : [...valeurs, option],
                )
              }
            />
            <span>{option}</span>
          </label>
        ))}
      </div>
      {erreur && (
        <span className="form-error" role="alert">
          {erreur}
        </span>
      )}
    </fieldset>
  );
}

interface ChampCodesProps {
  id: string;
  label: string;
  exemple: string;
  valeurs: string[];
  onChange: (valeurs: string[]) => void;
  disabled?: boolean;
}

/** Saisie de codes « système|code » sous forme d'étiquettes. */
function ChampCodes({ id, label, exemple, valeurs, onChange, disabled }: ChampCodesProps) {
  const [saisie, setSaisie] = useState("");
  const [erreurFormat, setErreurFormat] = useState<string | null>(null);

  function ajouter() {
    const code = saisie.trim();
    if (!code) return;
    if (!estCodeValide(code)) {
      setErreurFormat(`Format attendu « système|code », par ex. ${exemple}`);
      return;
    }
    if (!valeurs.includes(code)) onChange([...valeurs, code]);
    setSaisie("");
    setErreurFormat(null);
  }

  return (
    <div className="form-field">
      <label htmlFor={id}>{label}</label>
      <div className="tag-input">
        <input
          id={id}
          type="text"
          value={saisie}
          placeholder="système|code"
          disabled={disabled}
          onChange={(event) => {
            setSaisie(event.target.value);
            if (erreurFormat) setErreurFormat(null);
          }}
          onKeyDown={(event) => {
            if (event.key === "Enter") {
              event.preventDefault();
              ajouter();
            }
          }}
        />
        <button className="btn btn-secondary btn-sm" type="button" onClick={ajouter} disabled={disabled}>
          Ajouter
        </button>
      </div>

      {valeurs.length > 0 && (
        <ul className="tag-list">
          {valeurs.map((code) => (
            <li key={code} className="tag">
              <span>{code}</span>
              <button
                className="tag-remove"
                type="button"
                aria-label={`Retirer ${code}`}
                disabled={disabled}
                onClick={() => onChange(valeurs.filter((valeur) => valeur !== code))}
              >
                ×
              </button>
            </li>
          ))}
        </ul>
      )}

      <span className="form-hint">Exemple : {exemple}</span>
      {erreurFormat && (
        <span className="form-error" role="alert">
          {erreurFormat}
        </span>
      )}
    </div>
  );
}
