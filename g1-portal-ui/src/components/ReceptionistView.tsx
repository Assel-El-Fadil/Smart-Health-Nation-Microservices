import React, { useState } from 'react';
import {
  verifyDgsn, matchPatientMPI, fetchConsent, saveConsent,
  mergeOrSplitIdentities, fetchMergeHistory, RequestActor,
} from '../api';
import { ConsentRecord, DgsnVerifyResponse, MergeLog, MergeResponse, PatientCard } from '../types';
import {
  ShieldCheck, Search, CheckCircle2, XCircle, AlertTriangle, GitMerge,
  Scissors, History, FileSignature, Building2, BadgeCheck, Link2,
  CheckCheck, Info, Hospital,
} from 'lucide-react';

interface Props { actor: RequestActor; }

export const ReceptionistView: React.FC<Props> = ({ actor }) => {
  const [cnieInput, setCnieInput]         = useState('');
  const [dgsnLoading, setDgsnLoading]     = useState(false);
  const [dgsnResult, setDgsnResult]       = useState<DgsnVerifyResponse | null>(null);
  const [dgsnError, setDgsnError]         = useState<string | null>(null);

  const [matchingLoading, setMatchingLoading] = useState(false);
  const [matchedPatient, setMatchedPatient]   = useState<PatientCard | null>(null);

  const [consent, setConsent]               = useState<ConsentRecord | null>(null);
  const [consentSaving, setConsentSaving]   = useState(false);
  const [consentMsg, setConsentMsg]         = useState<string | null>(null);

  const [sourceIns, setSourceIns]   = useState('');
  const [targetIns, setTargetIns]   = useState('');
  const [motif, setMotif]           = useState('');
  const [mergeAction, setMergeAction] = useState<'MERGE' | 'SPLIT'>('MERGE');
  const [mergeLoading, setMergeLoading] = useState(false);
  const [mergeResult, setMergeResult]   = useState<MergeResponse | null>(null);
  const [mergeError, setMergeError]     = useState<string | null>(null);
  const [history, setHistory]           = useState<MergeLog[]>([]);

  const handleVerify = async (cnieToVerify?: string) => {
    const c = (cnieToVerify || cnieInput).trim();
    if (!c) return;
    setDgsnLoading(true); setDgsnError(null); setDgsnResult(null);
    setMatchedPatient(null); setConsent(null);
    try {
      const res = await verifyDgsn(c, actor);
      setDgsnResult(res);
      if (res.status === 'VALID') await probeMpi(c);
    } catch (e: unknown) {
      setDgsnError(e instanceof Error ? e.message : 'Erreur de connexion au Tiers de Confiance DGSN');
    } finally { setDgsnLoading(false); }
  };

  const probeMpi = async (cnie: string) => {
    setMatchingLoading(true);
    try {
      const r = await matchPatientMPI({ cnie }, actor);
      if (r.patient) {
        setMatchedPatient(r.patient);
        try { setConsent(await fetchConsent(r.patient.ins, actor)); } catch { /* ok */ }
      }
    } finally { setMatchingLoading(false); }
  };

  const handleConsent = async (field: 'care' | 'ai') => {
    if (!matchedPatient) return;
    const newCare = field === 'care' ? !(consent?.care_allowed ?? true) : (consent?.care_allowed ?? true);
    const newAi   = field === 'ai'   ? !(consent?.ai_training_allowed ?? false) : (consent?.ai_training_allowed ?? false);
    setConsentSaving(true); setConsentMsg(null);
    try {
      setConsent(await saveConsent(matchedPatient.ins, newCare, newAi, actor));
      setConsentMsg('Consentement mis à jour avec succès (Loi 09-08).');
    } catch (e: unknown) { setConsentMsg(e instanceof Error ? e.message : 'Échec de mise à jour'); }
    finally { setConsentSaving(false); }
  };

  const handleMerge = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!sourceIns.trim() || !targetIns.trim()) return;
    setMergeLoading(true); setMergeError(null); setMergeResult(null);
    try {
      const res = await mergeOrSplitIdentities(sourceIns.trim(), targetIns.trim(), motif.trim(), mergeAction, actor);
      setMergeResult(res);
      setHistory(await fetchMergeHistory(sourceIns.trim(), actor));
    } catch (e: unknown) { setMergeError(e instanceof Error ? e.message : 'Erreur lors de l’opération'); }
    finally { setMergeLoading(false); }
  };

  const loadHistory = async () => setHistory(await fetchMergeHistory(sourceIns.trim() || undefined, actor));

  const statusClass = dgsnResult ? (
    dgsnResult.status === 'VALID' ? 'valid' :
    dgsnResult.status === 'STOLEN' ? 'stolen' : 'unknown'
  ) : '';

  return (
    <div className="view-container">

      {/* ── HERO HEADER ─────────────────────────── */}
      <div className="section-hero">
        <div className="hero-badge"><Hospital size={12} /> Guichet d'Admission</div>
        <h2>Vérification d'identité &amp; Réceptionniste</h2>
        <p>
          Contrôle d'authenticité CNIE via le Tiers de Confiance DGSN, qualification de l'Identité
          Nationale de Santé (INS) et gouvernance des consentements (Loi 09-08 / CNDP).
        </p>
      </div>

      <div className="grid-two-cols">

        {/* ══ CARTE GAUCHE : DGSN & INS ════════════ */}
        <div className="card">
          <div className="card-header">
            <div className="card-icon-wrap"><ShieldCheck size={20} /></div>
            <div className="card-header-text">
              <h3>Simulateur Tiers de Confiance DGSN</h3>
              <p>Contrôle officiel de la pièce d'identité présentée à l'admission.</p>
            </div>
            <span className="step-pill">Étape 1</span>
          </div>

          {/* Input CNIE */}
          <div className="form-group">
            <label className="form-label" htmlFor="cnie-input">Numéro CNIE</label>
            <div className="input-with-btn">
              <input
                id="cnie-input"
                className="text-input"
                type="text"
                value={cnieInput}
                onChange={e => setCnieInput(e.target.value.toUpperCase())}
                placeholder="Saisir la CNIE (ex : AB123456)"
                maxLength={10}
              />
              <button className="btn btn-primary" onClick={() => handleVerify()} disabled={dgsnLoading || !cnieInput.trim()}>
                <Search size={15} />
                {dgsnLoading ? 'Contrôle…' : 'Vérifier'}
              </button>
            </div>
          </div>

          {/* Error */}
          {dgsnError && (
            <div className="alert alert-error">
              <XCircle size={16} /> {dgsnError}
            </div>
          )}

          {/* Result box */}
          {dgsnResult && (
            <div className={`result-box ${statusClass}`}>
              <div className="result-icon">
                {statusClass === 'valid'   && <CheckCircle2 size={20} />}
                {statusClass === 'stolen'  && <XCircle size={20} />}
                {statusClass === 'unknown' && <AlertTriangle size={20} />}
              </div>
              <div className="result-body">
                <span className="result-pill">{dgsnResult.status}</span>
                {dgsnResult.nom && (
                  <div className="result-name">{dgsnResult.nom} {dgsnResult.prenom}</div>
                )}
                <div className="result-meta">
                  {dgsnResult.date_naissance && <span>Né(e) le {dgsnResult.date_naissance}</span>}
                  {dgsnResult.sexe && <span>Sexe : {dgsnResult.sexe}</span>}
                  <span style={{ fontStyle: 'italic' }}>{dgsnResult.message}</span>
                </div>
              </div>
            </div>
          )}

          {/* MPI Loading */}
          {matchingLoading && (
            <div className="alert alert-info"><Info size={16} /> Rapprochement de l'INS en cours…</div>
          )}

          {/* INS Card */}
          {matchedPatient && (
            <div className="ins-card">
              <div className="ins-card-title">
                <BadgeCheck size={17} /> Identité Nationale de Santé Rapprochée
              </div>
              <div className="meta-grid">
                <div className="meta-cell">
                  <span className="meta-label">INS Unique</span>
                  <span className="ins-mono">{matchedPatient.ins}</span>
                </div>
                <div className="meta-cell">
                  <span className="meta-label">Statut Identité</span>
                  <span className="meta-value">
                    <span className={`badge badge-${matchedPatient.statut === 'QUALIFIEE' ? 'success' : matchedPatient.statut === 'PROVISOIRE' ? 'warning' : 'neutral'}`}>
                      {matchedPatient.statut}
                    </span>
                  </span>
                </div>
                <div className="meta-cell">
                  <span className="meta-label">Organisme AMO</span>
                  <span className="meta-value">{matchedPatient.organisme_amo || 'CNSS'}</span>
                </div>
                <div className="meta-cell">
                  <span className="meta-label">Droits / ALD</span>
                  <span className="meta-value">
                    {matchedPatient.droits_ouverts
                      ? <><CheckCheck size={14} style={{ color: 'var(--success)' }} /> Droits ouverts</>
                      : <><XCircle size={14} style={{ color: 'var(--danger)' }} /> Fermés</>}
                    {matchedPatient.statut_ald && <>&nbsp;· <span className="badge badge-warning">ALD 100%</span></>}
                  </span>
                </div>
              </div>
              <div>
                <span className="meta-label" style={{ display: 'block', marginBottom: 6 }}>Identifiants hospitaliers rattachés (IPP)</span>
                <div className="ipp-row">
                  {matchedPatient.ipps?.length > 0
                    ? matchedPatient.ipps.map((r, i) => (
                        <span key={i} className="ipp-tag">
                          <Building2 size={11} /> {r.establishment_code} : <code style={{ border: 'none', background: 'none', padding: 0 }}>{r.ipp}</code>
                        </span>
                      ))
                    : <em style={{ color: 'var(--text-muted)', fontSize: '0.84rem' }}>Aucun identifiant hospitalier rattaché</em>}
                </div>
              </div>
            </div>
          )}
        </div>

        {/* ══ CARTE DROITE : Consent + Merge ══════ */}
        <div className="card">

          {/* Consent section */}
          <div className="card-header">
            <div className="card-icon-wrap"><FileSignature size={20} /></div>
            <div className="card-header-text">
              <h3>Recueil du Consentement (Loi 09-08)</h3>
              <p>Gestion des autorisations d'accès aux données cliniques et au contrôle automatisé.</p>
            </div>
            <span className="step-pill">Étape 2</span>
          </div>

          {matchedPatient ? (
            <div className="consent-block">
              <div className="consent-item">
                <div className="consent-item-body">
                  <strong>Autorisation des soins &amp; accès DPI</strong>
                  <p>Permet la consultation du dossier médical aux praticiens de santé habilités.</p>
                  <div className="consent-item-status">
                    Statut :&nbsp;
                    <strong className={consent?.care_allowed ? 'text-success' : 'text-danger'}>
                      {consent?.care_allowed ? 'Autorisé' : 'Refusé'}
                    </strong>
                  </div>
                </div>
                <button className={`toggle ${consent?.care_allowed ? 'on' : 'off'}`} onClick={() => handleConsent('care')} disabled={consentSaving}>
                  {consent?.care_allowed ? 'ON' : 'OFF'}
                </button>
              </div>

              <div className="consent-item">
                <div className="consent-item-body">
                  <strong>Traitement automatisé anti-fraude AMO</strong>
                  <p>Autorise l'analyse algorithmique préalable pour un remboursement accéléré sous 24 h.</p>
                  <div className="consent-item-status">
                    Statut :&nbsp;
                    <strong className={consent?.ai_training_allowed ? 'text-success' : 'text-danger'}>
                      {consent?.ai_training_allowed ? 'Autorisé' : 'Refusé'}
                    </strong>
                  </div>
                </div>
                <button className={`toggle ${consent?.ai_training_allowed ? 'on' : 'off'}`} onClick={() => handleConsent('ai')} disabled={consentSaving}>
                  {consent?.ai_training_allowed ? 'ON' : 'OFF'}
                </button>
              </div>

              {consentMsg && (
                <div className="alert alert-info"><CheckCircle2 size={16} /> {consentMsg}</div>
              )}
              {consent?.updated_by && (
                <div className="audit-row">Dernière mise à jour : <em>{consent.updated_by}</em></div>
              )}
            </div>
          ) : (
            <div className="empty-state">
              <ShieldCheck size={40} />
              <p>Vérifiez une identité par CNIE pour afficher et modifier ses consentements.</p>
            </div>
          )}

          <hr className="divider" />

          {/* Merge/Split section */}
          <div className="card-header" style={{ borderBottom: 'none', paddingBottom: 0 }}>
            <div className="card-icon-wrap"><GitMerge size={20} /></div>
            <div className="card-header-text">
              <h3>Cycle de Vie Identité — Fusion &amp; Séparation</h3>
              <p>Résolution des doublons avec transfert d'identifiants hospitaliers et traçabilité d'audit.</p>
            </div>
            <span className="step-pill">Étape 3</span>
          </div>

          <form onSubmit={handleMerge} className="merge-form">
            <div className="form-row">
              <div className="form-group flex-1">
                <label className="form-label" htmlFor="source-ins-input">INS Source (Doublon)</label>
                <input
                  id="source-ins-input"
                  className="text-input"
                  type="text"
                  value={sourceIns}
                  onChange={e => setSourceIns(e.target.value)}
                  placeholder="ex : INS-MA-2026-88492099"
                  required
                />
              </div>
              <div className="form-group flex-1">
                <label className="form-label" htmlFor="target-ins-input">INS Cible (Identité Maître)</label>
                <input
                  id="target-ins-input"
                  className="text-input"
                  type="text"
                  value={targetIns}
                  onChange={e => setTargetIns(e.target.value)}
                  placeholder="ex : INS-MA-2026-88492014"
                  required
                />
              </div>
            </div>

            <div className="form-group">
              <label className="form-label" htmlFor="motif-input">Motif de l'opération</label>
              <input
                id="motif-input"
                className="text-input"
                type="text"
                value={motif}
                onChange={e => setMotif(e.target.value)}
                placeholder="Raison médicale ou administrative (ex : doublon admission urgences)"
                required
              />
            </div>

            <div className="action-selector">
              <label className="radio-option">
                <input type="radio" name="action" value="MERGE" checked={mergeAction === 'MERGE'} onChange={() => setMergeAction('MERGE')} />
                <GitMerge size={15} /> Fusionner (MERGE)
              </label>
              <label className="radio-option">
                <input type="radio" name="action" value="SPLIT" checked={mergeAction === 'SPLIT'} onChange={() => setMergeAction('SPLIT')} />
                <Scissors size={15} /> Séparer (SPLIT)
              </label>
            </div>

            <div className="action-row-btns">
              <button type="button" className="btn btn-ghost" onClick={loadHistory}>
                <History size={15} /> Historique d'audit
              </button>
              <button type="submit" className="btn btn-primary" disabled={mergeLoading || !sourceIns.trim() || !targetIns.trim()}>
                <Link2 size={15} /> {mergeLoading ? 'Exécution…' : `Appliquer ${mergeAction}`}
              </button>
            </div>
          </form>

          {mergeError && <div className="alert alert-error"><XCircle size={16} /> {mergeError}</div>}

          {mergeResult && (
            <div className="alert alert-success">
              <CheckCircle2 size={16} />
              <div>
                <strong>Opération {mergeResult.action} effectuée.</strong>
                {mergeResult.idempotent && <span className="idempotent-badge">Idempotent</span>}
                <div>Source {mergeResult.source_ins} → Statut : <strong>{mergeResult.source_status}</strong></div>
                {mergeResult.redirect_to_ins && <div>Redirigé vers INS maître : <strong>{mergeResult.redirect_to_ins}</strong></div>}
                {mergeResult.transferred_ipps.length > 0 && (
                  <div>Identifiants transférés : {mergeResult.transferred_ipps.map((r, i) => <code key={i}>{r.establishment_code}:{r.ipp}</code>)}</div>
                )}
              </div>
            </div>
          )}

          {history.length > 0 && (
            <div>
              <div className="sub-title" style={{ marginBottom: 10 }}><History size={15} /> Registre d'audit des fusions / séparations</div>
              <div className="table-wrap">
                <table className="data-table">
                  <thead>
                    <tr>
                      <th>Date</th><th>Action</th><th>Source</th><th>Cible</th><th>Opérateur</th><th>Motif</th>
                    </tr>
                  </thead>
                  <tbody>
                    {history.map(h => (
                      <tr key={h.id}>
                        <td style={{ color: 'var(--text-muted)', fontSize: '0.78rem' }}>{new Date(h.createdAt).toLocaleTimeString()}</td>
                        <td><span className={`tpill tpill-${h.action.toLowerCase()}`}>{h.action}</span></td>
                        <td><code>{h.sourceIns}</code></td>
                        <td><code>{h.targetIns}</code></td>
                        <td>{h.acteur}</td>
                        <td style={{ color: 'var(--text-muted)', fontSize: '0.8rem' }}>{h.motif}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </div>
          )}
        </div>
      </div>
    </div>
  );
};
