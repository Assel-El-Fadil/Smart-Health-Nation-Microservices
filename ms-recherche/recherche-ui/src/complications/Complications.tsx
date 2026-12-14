import { useEffect, useMemo, useState } from 'react';
import {
  Activity,
  AlertCircle,
  ArrowRight,
  Check,
  ChevronDown,
  CircleHelp,
  ClipboardList,
  HeartPulse,
  LockKeyhole,
  Sparkles,
  Stethoscope,
} from 'lucide-react';
import { request, SessionExpired, type AccessTokenProvider, type ModelInfo, type ModelsResponse, type Prediction } from './api';
import './complications.css';

function factorOrigin(description?: string | null) {
  const match = description?.match(/\[(disponible|imputee|imputée|manquante)\]$/i);
  if (match?.[1].toLowerCase().startsWith('disponible')) return 'Renseignée';
  if (match?.[1].toLowerCase().startsWith('imput')) return 'Traitée par le modèle';
  if (match) return 'Non renseignée';
  return null;
}

function factorDirection(impact: string, description?: string | null) {
  if (description?.startsWith('Importance globale du modèle')) return 'Variable importante dans le modèle';
  if (impact === 'augmente_risque') return 'A tiré l’estimation vers le haut';
  if (impact === 'diminue_risque') return 'A tiré l’estimation vers le bas';
  return 'Influence neutre';
}

function cleanFactorDescription(description?: string | null) {
  return description?.replace(/\s*\[(disponible|imputee|imputée|manquante)\]$/i, '') || '';
}

function warningForClinician(warning?: string | null) {
  if (!warning) return null;
  if (warning.includes('cible_simulee')) {
    return 'Modèle de démonstration : cette estimation n’a pas de valeur clinique et ne doit pas guider une décision de soin.';
  }
  return warning;
}

const labels: Record<string, string> = {
  age: 'Âge',
  sexe_homme: 'Sexe masculin',
  hba1c: 'Hémoglobine glyquée (HbA1c)',
  glycemie: 'Glycémie',
  creatinine: 'Créatinine',
  dfg: 'Débit de filtration glomérulaire',
  microalbuminurie: 'Microalbuminurie',
  uree: 'Urée',
  potassium: 'Potassium',
  sodium: 'Sodium',
  imc: 'Indice de masse corporelle',
  tension_systolique: 'Tension systolique',
  tension_diastolique: 'Tension diastolique',
  diabete_anciennete_ans: 'Ancienneté du diabète',
  visites: 'Visites',
  hospitalisations: 'Hospitalisations',
  prescriptions: 'Traitements',
  complications: 'Antécédents de complications',
};
const suffixes: Record<string, string> = {
  derniere: 'Dernière valeur',
  moyenne: 'Moyenne',
  min: 'Minimum',
  max: 'Maximum',
  pente_an: 'Évolution annuelle',
  nb: 'Nombre de mesures',
  jours_depuis: 'Jours depuis la dernière mesure',
  ans: 'Années',
};
const categoryOrder = ['Profil', 'Analyses biologiques', 'Antécédents et suivi', 'Autres variables'];
const essentialFeatures = [
  'age',
  'sexe_homme',
  'hba1c_derniere',
  'glycemie_derniere',
  'creatinine_derniere',
  'dfg_derniere',
  'diabete_anciennete_ans',
];

function featureLabel(name: string) {
  if (labels[name]) return labels[name];
  const split = name.lastIndexOf('_');
  const base = split > 0 ? name.slice(0, split) : name;
  const suffix = split > 0 ? name.slice(split + 1) : '';
  const baseLabel = labels[base] || base.replaceAll('_', ' ').replace(/^./, (s) => s.toUpperCase());
  return suffixes[suffix] ? `${baseLabel} · ${suffixes[suffix]}` : baseLabel;
}

function featureGroup(name: string) {
  if (name === 'age' || name === 'sexe_homme') return 'Profil';
  if (
    /^(hba1c|glycemie|creatinine|dfg|microalbuminurie|uree|potassium|sodium|cholesterol|triglycerides|tension)/.test(
      name,
    )
  )
    return 'Analyses biologiques';
  if (/^(diabete|visites|hospitalisations|prescriptions|complications|medicaments|comorbidites)/.test(name))
    return 'Antécédents et suivi';
  return 'Autres variables';
}

type ComplicationsProps = {
  apiBase: string;
  getAccessToken: AccessTokenProvider;
  reconnect?: () => void;
};

export default function Complications({ apiBase, getAccessToken, reconnect }: ComplicationsProps) {
  const [activeModel, setActiveModel] = useState<ModelInfo>();
  const [attempt, setAttempt] = useState(0);
  const [values, setValues] = useState<Record<string, string>>({});
  const [prediction, setPrediction] = useState<Prediction | null>(null);
  const [error, setError] = useState<Error | null>(null);
  const [predicting, setPredicting] = useState(false);

  useEffect(() => {
    const controller = new AbortController();
    const { signal } = controller;
    setError(null);
    request<ModelsResponse>(`${apiBase}/models`, getAccessToken, { signal })
      .then(({ modeles, modele_actif }) => {
        if (signal.aborted) return;
        const model =
          modeles.find((m) => m.version === modele_actif) ?? modeles.find((m) => m.actif) ?? modeles[0];
        if (!model) throw new Error('Aucun modèle disponible pour le moment.');
        setActiveModel(model);
      })
      .catch((cause) => {
        if (!signal.aborted) setError(cause instanceof Error ? cause : new Error('Chargement impossible.'));
      });
    return () => controller.abort();
  }, [apiBase, getAccessToken, attempt]);

  const primaryFields = essentialFeatures.filter((feature) => activeModel?.colonnes_entree.includes(feature));
  const advancedGroups = useMemo(() => {
    const grouped = new Map<string, string[]>();
    for (const feature of activeModel?.colonnes_entree || []) {
      if (essentialFeatures.includes(feature)) continue;
      const group = featureGroup(feature);
      grouped.set(group, [...(grouped.get(group) || []), feature]);
    }
    return categoryOrder
      .filter((group) => grouped.has(group))
      .map((group) => [group, grouped.get(group)!] as const);
  }, [activeModel]);

  const renderField = (field: string) => (
    <label className="field" key={field}>
      <span>
        {featureLabel(field)}
        {field === 'sexe_homme' && <small>0 = féminin · 1 = masculin</small>}
      </span>
      {field === 'sexe_homme' ? (
        <select
          value={values[field] ?? ''}
          onChange={(event) => setValues({ ...values, [field]: event.target.value })}
        >
          <option value="">Non renseigné</option>
          <option value="0">Féminin</option>
          <option value="1">Masculin</option>
        </select>
      ) : (
        <input
          type="number"
          step="any"
          value={values[field] ?? ''}
          onChange={(event) => setValues({ ...values, [field]: event.target.value })}
          placeholder="Non renseigné"
        />
      )}
    </label>
  );

  async function predire(event: React.FormEvent) {
    event.preventDefault();
    if (!activeModel || predicting) return;
    setPrediction(null);
    const features: Record<string, number> = {};
    for (const [key, value] of Object.entries(values)) if (value.trim() !== '') features[key] = Number(value);
    if (!Object.keys(features).length) {
      setError(new Error('Renseignez au moins une variable clinique.'));
      return;
    }
    if (Object.values(features).some((value) => !Number.isFinite(value))) {
      setError(new Error('Vérifiez les valeurs numériques saisies.'));
      return;
    }
    setPredicting(true);
    setError(null);
    try {
      const result = await request<Prediction>(`${apiBase}/predict`, getAccessToken, {
        method: 'POST',
        body: JSON.stringify({ version_modele: activeModel.version, features }),
      });
      setPrediction(result);
    } catch (e) {
      setError(e instanceof Error ? e : new Error('La prédiction a échoué.'));
    } finally {
      setPredicting(false);
    }
  }

  const risque = prediction?.niveau_risque.toLowerCase();
  const probability = prediction ? Math.round(prediction.probabilite_complication * 100) : 0;

  return (
    <div className="ia-complications">
      <section className="intro-row">
        <div>
          <h1>
            Évaluation des <em>complications</em>
          </h1>
          <p className="intro-copy">
            Analysez les facteurs cliniques disponibles et consultez une estimation du risque du profil
            étudié.
          </p>
        </div>
        <div className="intro-icon">
          <HeartPulse size={31} />
          <span>
            IA
            <br />
            CLINIQUE
          </span>
        </div>
      </section>

      <div className="ia-grid">
        <section className="workspace-main">
          <div className="section-title">
            <div>
              <div className="step-label">
                <span>01</span> DONNÉES CLINIQUES
              </div>
              <h2>Profil du patient</h2>
              <p>Renseignez les variables disponibles. Les champs vides ne sont pas transmis.</p>
            </div>
          </div>
          <form onSubmit={predire}>
            {activeModel ? (
              <div className="feature-entry">
                {primaryFields.length > 0 && (
                  <section className="primary-fields">
                    <div className="primary-fields-heading">
                      <div>
                        <h3>Informations principales</h3>
                        <p>Renseignez les informations disponibles ; laissez les autres champs vides.</p>
                      </div>
                      <Stethoscope size={18} />
                    </div>
                    <div className="field-grid">{primaryFields.map(renderField)}</div>
                  </section>
                )}
                {advancedGroups.length > 0 && (
                  <details className="advanced-fields" open={primaryFields.length === 0}>
                    <summary>
                      <span>
                        <ClipboardList size={17} />
                        {primaryFields.length ? 'Ajouter des données complémentaires' : 'Variables du modèle'}
                      </span>
                      <span className="group-count">
                        {activeModel.colonnes_entree.length - primaryFields.length} variables{' '}
                        <ChevronDown size={15} />
                      </span>
                    </summary>
                    <p className="advanced-help">
                      Les mesures complémentaires sont facultatives et regroupées par catégorie.
                    </p>
                    <div className="feature-groups">
                      {advancedGroups.map(([group, fields]) => (
                        <details className="feature-group" key={group}>
                          <summary>
                            <span>
                              {group === 'Profil' ? (
                                <Stethoscope size={17} />
                              ) : group === 'Analyses biologiques' ? (
                                <Activity size={17} />
                              ) : (
                                <ClipboardList size={17} />
                              )}
                              {group}
                            </span>
                            <span className="group-count">
                              {fields.length} variables <ChevronDown size={15} />
                            </span>
                          </summary>
                          <div className="field-grid">{fields.map(renderField)}</div>
                        </details>
                      ))}
                    </div>
                  </details>
                )}
                <p className="imputation-note">
                  Les champs laissés vides ne sont pas envoyés ; le modèle les traite selon les données
                  apprises à l’entraînement.
                </p>
              </div>
            ) : (
              <div className="empty-state">
                <CircleHelp size={20} />
                {error ? 'Modèle indisponible' : 'Chargement des modèles…'}
              </div>
            )}
            {error && (
              <div className="error-banner" role="alert">
                <AlertCircle size={17} />
                <span>{error.message}</span>
                {error instanceof SessionExpired && reconnect ? (
                  <button type="button" onClick={reconnect}>
                    Se reconnecter
                  </button>
                ) : (
                  !activeModel && (
                    <button type="button" onClick={() => setAttempt((n) => n + 1)}>
                      Réessayer
                    </button>
                  )
                )}
              </div>
            )}
            <div className="form-actions">
              <span>
                <LockKeyhole size={14} /> Données envoyées au service IA sécurisé
              </span>
              <button className="primary-button" disabled={predicting || !activeModel}>
                {predicting ? (
                  'Analyse en cours…'
                ) : (
                  <>
                    Lancer l’évaluation <ArrowRight size={16} />
                  </>
                )}
              </button>
            </div>
          </form>
        </section>

        <aside className="result-panel" aria-live="polite">
          <div className="result-kicker">
            <Sparkles size={15} /> RÉSULTAT DE L’ANALYSE
          </div>
          {prediction ? (
            <div className="result-content">
              <div className={`risk-orb ${risque}`}>
                <span>
                  {probability}
                  <small>%</small>
                </span>
                <div className="orb-caption">probabilité estimée</div>
              </div>
              <div className={`risk-label ${risque}`}>
                {prediction.niveau_risque === 'ELEVE'
                  ? 'Risque élevé'
                  : prediction.niveau_risque === 'MODERE'
                    ? 'Risque modéré'
                    : 'Risque faible'}
              </div>
              <p className="result-meta">
                Modèle {prediction.version_modele} · Seuil {Math.round(prediction.seuil_decision * 100)}%
              </p>
              <div className="factor-heading">
                Ce qui a influencé l’estimation <span>{prediction.facteurs_explicatifs.length}</span>
              </div>
              <p className="factor-intro">
                Ces éléments expliquent le calcul du modèle. Ils ne prouvent pas une relation de cause à
                effet.
              </p>
              <ul className="factor-list">
                {prediction.facteurs_explicatifs.map((factor) => {
                  const origin = factorOrigin(factor.description);
                  const detail = cleanFactorDescription(factor.description);
                  return (
                    <li key={factor.variable}>
                      <span className={`factor-dot ${factor.impact}`} aria-hidden="true" />
                      <span className="factor-copy">
                        <strong>{featureLabel(factor.variable)}</strong>
                        <small className={`factor-direction ${factor.impact}`}>
                          {factorDirection(factor.impact, factor.description)}
                        </small>
                        {origin && (
                          <span
                            className={`origin-badge ${origin === 'Renseignée' ? 'provided' : 'processed'}`}
                          >
                            {origin}
                          </span>
                        )}
                        {factor.valeur !== null && factor.valeur !== undefined && (
                          <small className="factor-value">
                            Valeur prise en compte : {factor.valeur}
                            {detail.match(/\(([^)]+)\)/)?.[1] ? ` ${detail.match(/\(([^)]+)\)/)?.[1]}` : ''}
                          </small>
                        )}
                        {detail && (
                          <details className="factor-detail">
                            <summary>Détail</summary>
                            <span>
                              {detail}.{' '}
                              {detail.startsWith('Importance globale du modèle')
                                ? `Importance technique : ${factor.contribution.toFixed(2)}. Cette importance ne donne pas le sens de l’influence.`
                                : `Contribution technique : ${factor.contribution > 0 ? '+' : ''}${factor.contribution.toFixed(2)} en log-odds ; ce n’est pas un pourcentage.`}
                            </span>
                          </details>
                        )}
                      </span>
                    </li>
                  );
                })}
              </ul>
              {warningForClinician(prediction.avertissement) && (
                <div className="warning-note">
                  <AlertCircle size={15} />
                  {warningForClinician(prediction.avertissement)}
                </div>
              )}
              {prediction.cible !== 'cible_simulee' && (
                <div className="clinical-note">
                  <Check size={16} />
                  <span>
                    Cette estimation est une aide à la décision. Elle ne remplace pas l’évaluation clinique du
                    médecin.
                  </span>
                </div>
              )}
            </div>
          ) : (
            <div className="result-empty">
              <div className="empty-art">
                <HeartPulse size={33} />
                <span>
                  <Sparkles size={14} />
                </span>
              </div>
              <h3>Votre résultat apparaîtra ici</h3>
              <p>
                Complétez les données cliniques et lancez l’évaluation pour visualiser le niveau de risque et
                ses principaux facteurs.
              </p>
              <div className="empty-rule" />
              <div className="privacy-row">
                <LockKeyhole size={15} /> Les valeurs restent dans le formulaire jusqu’à votre départ
              </div>
            </div>
          )}
        </aside>
      </div>
      <div className="disclaimer">
        <span className="disclaimer-mark">i</span>
        <p>
          <strong>Modèle expérimental.</strong> Les estimations de démonstration ne doivent pas guider une
          décision de soin.
        </p>
      </div>
    </div>
  );
}
