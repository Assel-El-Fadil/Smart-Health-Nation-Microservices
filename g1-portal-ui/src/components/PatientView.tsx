import React, { useEffect, useState } from 'react';
import {
  fetchConsent,
  fetchPatientByIns,
  fetchPatientReimbursements,
  RequestActor,
  saveConsent,
} from '../api';
import { ConsentRecord, FseItem, PatientCard } from '../types';
import {
  User,
  CreditCard,
  Scale,
  Lock,
  CheckCircle2,
  XCircle,
  RefreshCw,
  Building2,
  Star,
  HeartPulse,
  Info,
  ShieldCheck,
} from 'lucide-react';

interface Props {
  actor: RequestActor;
}

export const PatientView: React.FC<Props> = ({ actor }) => {
  const [insInput, setInsInput] = useState(actor.ins || '');
  const [loading, setLoading] = useState(false);
  const [patient, setPatient] = useState<PatientCard | null>(null);

  const [consent, setConsent] = useState<ConsentRecord | null>(null);
  const [consentSaving, setConsentSaving] = useState(false);
  const [consentNotice, setConsentNotice] = useState<string | null>(null);

  const [reimbursements, setReimbursements] = useState<FseItem[]>([]);

  const loadPatientData = async (targetIns: string) => {
    const trimmed = targetIns.trim();
    if (!trimmed) {
      setPatient(null);
      setConsent(null);
      setReimbursements([]);
      return;
    }
    setLoading(true);
    setConsentNotice(null);
    try {
      // 1. Fetch Patient Info from ms-identite-ins database
      const p = await fetchPatientByIns(trimmed, actor);
      setPatient(p);

      // 2. Fetch Consent (Loi 09-08)
      try {
        const c = await fetchConsent(trimmed, actor);
        setConsent(c);
      } catch {
        setConsent(null);
      }

      // 3. Fetch Reimbursements
      const reimbRes = await fetchPatientReimbursements(trimmed, actor);
      setReimbursements(reimbRes.items);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    if (insInput) {
      loadPatientData(insInput);
    }
  }, []);

  const handleToggleConsent = async (field: 'care' | 'ai') => {
    if (!patient) return;
    const newCare = field === 'care' ? !consent?.care_allowed : (consent?.care_allowed ?? true);
    const newAi = field === 'ai' ? !consent?.ai_training_allowed : (consent?.ai_training_allowed ?? false);

    setConsentSaving(true);
    setConsentNotice(null);
    try {
      const updated = await saveConsent(patient.ins, newCare, newAi, actor);
      setConsent(updated);
      setConsentNotice(
        'Votre préférence de consentement a été enregistrée conformément à la Loi 09-08.'
      );
    } catch (err: unknown) {
      setConsentNotice(err instanceof Error ? err.message : 'Échec de la mise à jour');
    } finally {
      setConsentSaving(false);
    }
  };

  const totalRembourse = reimbursements.reduce((acc, f) => acc + f.part_amo_remboursee, 0);
  const totalResteACharge = reimbursements.reduce((acc, f) => acc + f.reste_a_charge, 0);

  return (
    <div className="view-container">
      {/* ── HERO HEADER ─────────────────────────── */}
      <div className="section-hero">
        <div className="hero-badge">
          <HeartPulse size={12} /> Portail Citoyen
        </div>
        <h2>Espace Citoyen &amp; Assuré Social</h2>
        <p>
          Consultez votre Identité Nationale de Santé (INS), gérez vos autorisations de
          consentement (Loi 09-08 / CNDP) et suivez vos remboursements d'assurance maladie en temps réel.
        </p>
      </div>

      {/* ── INS SELECTOR BAR ────────────────────── */}
      <div className="patient-selector">
        <label htmlFor="patientInsInput" className="patient-selector-label">
          Numéro INS de l'assuré :
        </label>
        <div className="input-with-btn" style={{ flex: 1 }}>
          <input
            id="patientInsInput"
            type="text"
            value={insInput}
            onChange={(e) => setInsInput(e.target.value)}
            className="text-input"
            placeholder="Saisir l'INS (ex : INS-MA-2026-88492014)"
          />
          <button
            className="btn btn-outline"
            onClick={() => loadPatientData(insInput)}
            disabled={loading || !insInput.trim()}
          >
            <RefreshCw size={15} />
            {loading ? 'Recherche…' : 'Rechercher'}
          </button>
        </div>
      </div>

      <div className="grid-two-cols">
        {/* ══ CARTE GAUCHE : Fiche INS ═════════════ */}
        <div className="card">
          <div className="card-header">
            <div className="card-icon-wrap">
              <User size={20} />
            </div>
            <div className="card-header-text">
              <h3>Fiche d'Identité Sanitaire</h3>
              <p>Identité numérique consolidée par le référentiel national INS.</p>
            </div>
            <span className="step-pill">Lecture seule</span>
          </div>

          {patient ? (
            <>
              <div className="profile-banner">
                <div className="avatar">
                  <User size={24} />
                </div>
                <div style={{ flex: 1 }}>
                  <div className="profile-name">
                    {patient.nom} {patient.prenom}
                  </div>
                  <div className="profile-cnie">CNIE : {patient.cnie || 'Non renseignée'}</div>
                </div>
                <span className="badge badge-success">{patient.statut}</span>
              </div>

              <div className="detail-grid">
                <div className="detail-box">
                  <span className="detail-lbl">INS Officiel</span>
                  <span className="detail-val">
                    <span className="ins-highlight">{patient.ins}</span>
                  </span>
                </div>
                <div className="detail-box">
                  <span className="detail-lbl">Couverture AMO</span>
                  <span className="detail-val">{patient.organisme_amo || 'CNSS'}</span>
                </div>
                <div className="detail-box">
                  <span className="detail-lbl">Droits Assurance Maladie</span>
                  <span className="detail-val">
                    {patient.droits_ouverts ? (
                      <>
                        <CheckCircle2 size={15} style={{ color: 'var(--success)' }} /> Droits ouverts
                      </>
                    ) : (
                      <>
                        <XCircle size={15} style={{ color: 'var(--danger)' }} /> Droits fermés
                      </>
                    )}
                  </span>
                </div>
                <div className="detail-box">
                  <span className="detail-lbl">Prise en charge ALD</span>
                  <span className="detail-val">
                    {patient.statut_ald ? (
                      <>
                        <Star size={15} style={{ color: '#d97706' }} /> Exonération 100 % (ALD)
                      </>
                    ) : (
                      'Taux standard 70 %'
                    )}
                  </span>
                </div>
                <div className="detail-box full">
                  <span className="detail-lbl">Dossiers hospitaliers rattachés (IPP)</span>
                  <div className="ipp-row" style={{ marginTop: 4 }}>
                    {patient.ipps && patient.ipps.length > 0 ? (
                      patient.ipps.map((ref, idx) => (
                        <span key={idx} className="ipp-tag">
                          <Building2 size={12} />
                          {ref.establishment_code} :{' '}
                          <code style={{ border: 'none', background: 'none', padding: 0 }}>
                            {ref.ipp}
                          </code>
                        </span>
                      ))
                    ) : (
                      <em style={{ color: 'var(--text-muted)', fontSize: '0.84rem' }}>Aucun identifiant hospitalier</em>
                    )}
                  </div>
                </div>
              </div>
            </>
          ) : (
            <div className="empty-state">
              <User size={40} />
              <p>Saisissez un numéro INS pour afficher la fiche sanitaire correspondante.</p>
            </div>
          )}
        </div>

        {/* ══ CARTE DROITE : Consentement ═══════════ */}
        <div className="card">
          <div className="card-header">
            <div className="card-icon-wrap">
              <Scale size={20} />
            </div>
            <div className="card-header-text">
              <h3>Vos Droits &amp; Consentements (Loi 09-08)</h3>
              <p>
                Vous contrôlez souverainement l'usage de vos données. Toute modification est
                tracée et horodatée dans le registre d'audit.
              </p>
            </div>
          </div>

          {patient ? (
            <div className="consent-block">
              <div className="consent-item">
                <div className="consent-item-body">
                  <strong>Partage clinique &amp; Dossier Médical Partagé (DPI)</strong>
                  <p>
                    Autorise les professionnels de santé habilités (médecins traitants,
                    spécialistes, hôpitaux) à consulter votre dossier médical lors de vos soins.
                  </p>
                  <div className="consent-item-status">
                    Statut :&nbsp;
                    <strong className={consent?.care_allowed ? 'text-success' : 'text-danger'}>
                      {consent?.care_allowed ? 'Autorisé' : 'Refusé'}
                    </strong>
                  </div>
                </div>
                <button
                  className={`toggle ${consent?.care_allowed ? 'on' : 'off'}`}
                  onClick={() => handleToggleConsent('care')}
                  disabled={consentSaving}
                >
                  {consent?.care_allowed ? 'ON' : 'OFF'}
                </button>
              </div>

              <div className="consent-item">
                <div className="consent-item-body">
                  <strong>Contrôle automatisé et audit prédictif AMO</strong>
                  <p>
                    Permet l'analyse automatisée de vos feuilles de soins pour
                    autoriser un remboursement accéléré sous 24 h.
                  </p>
                  <div className="consent-item-status">
                    Statut :&nbsp;
                    <strong className={consent?.ai_training_allowed ? 'text-success' : 'text-danger'}>
                      {consent?.ai_training_allowed ? 'Autorisé' : 'Refusé'}
                    </strong>
                  </div>
                </div>
                <button
                  className={`toggle ${consent?.ai_training_allowed ? 'on' : 'off'}`}
                  onClick={() => handleToggleConsent('ai')}
                  disabled={consentSaving}
                >
                  {consent?.ai_training_allowed ? 'ON' : 'OFF'}
                </button>
              </div>

              {consentNotice && (
                <div className="alert alert-info">
                  <Info size={16} />
                  {consentNotice}
                </div>
              )}

              <div className="legal-notice">
                <Lock size={15} />
                <span>
                  Protégé par les Lois <strong>09-08 (CNDP)</strong> et{' '}
                  <strong>54.23 (AMO)</strong>. En cas de refus du traitement automatisé, aucun
                  remboursement n'est rejeté : le dossier est orienté vers une validation
                  manuelle par un agent AMO.
                </span>
              </div>
            </div>
          ) : (
            <div className="empty-state">
              <Scale size={40} />
              <p>Recherchez un identifiant INS pour gérer les consentements de l'assuré.</p>
            </div>
          )}
        </div>
      </div>

      {/* ══ PLEINE LARGEUR : Remboursements AMO ════ */}
      <div className="card full-width-card">
        <div className="card-header">
          <div className="card-icon-wrap">
            <CreditCard size={20} />
          </div>
          <div className="card-header-text">
            <h3>Suivi des Remboursements AMO — Feuilles de Soins Électroniques (FSE)</h3>
            <p>
              Visualisez l'état d'avancement de vos prises en charge et remboursements
              de soins ambulatoires en temps réel.
            </p>
          </div>
          <span className="step-pill">
            <ShieldCheck size={11} style={{ display: 'inline', marginRight: 4 }} />
            Temps réel
          </span>
        </div>

        {/* KPI Strip */}
        <div className="kpi-strip">
          <div className="kpi-cell">
            <span className="kpi-lbl">Total Remboursé par l'AMO</span>
            <span className="kpi-val" style={{ color: '#6ee7b7' }}>
              {totalRembourse.toFixed(2)} MAD
            </span>
          </div>
          <div className="kpi-cell">
            <span className="kpi-lbl">Reste à Charge (Ticket Modérateur)</span>
            <span className="kpi-val" style={{ color: '#fcd34d' }}>
              {totalResteACharge.toFixed(2)} MAD
            </span>
          </div>
          <div className="kpi-cell">
            <span className="kpi-lbl">Dossiers traités</span>
            <span className="kpi-val">{reimbursements.length}</span>
          </div>
        </div>

        {reimbursements.length > 0 ? (
          <div className="table-wrap">
            <table className="data-table">
              <thead>
                <tr>
                  <th>N° FSE</th>
                  <th>Date du soin</th>
                  <th>Praticien (INPE)</th>
                  <th>Montant Facturé</th>
                  <th>Base Tarif (TNR)</th>
                  <th>Taux AMO</th>
                  <th>Part AMO Remboursée</th>
                  <th>Reste à charge</th>
                  <th>Statut</th>
                </tr>
              </thead>
              <tbody>
                {reimbursements.map((fse) => (
                  <tr key={fse.fse_id}>
                    <td>
                      <strong style={{ color: 'var(--teal)' }}>{fse.fse_id}</strong>
                    </td>
                    <td style={{ whiteSpace: 'nowrap', color: 'var(--text-muted)' }}>
                      {fse.date_soin}
                    </td>
                    <td>
                      <code>{fse.inpe_praticien}</code>
                    </td>
                    <td>{fse.montant_total_facture.toFixed(2)} MAD</td>
                    <td>{fse.base_tnr.toFixed(2)} MAD</td>
                    <td>
                      <strong>{(fse.taux_amo_applique * 100).toFixed(0)} %</strong>
                    </td>
                    <td className="text-success">
                      <strong>+{fse.part_amo_remboursee.toFixed(2)} MAD</strong>
                    </td>
                    <td className="text-warning">{fse.reste_a_charge.toFixed(2)} MAD</td>
                    <td>
                      <span className={`tpill tpill-${fse.statut_liquidation.toLowerCase()}`}>
                        {fse.statut_liquidation}
                      </span>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        ) : (
          <div className="empty-state">
            <CreditCard size={40} />
            <p>
              {patient
                ? 'Aucune feuille de soins enregistrée pour cet assuré.'
                : 'Saisissez un INS pour charger les remboursements correspondants.'}
            </p>
          </div>
        )}
      </div>
    </div>
  );
};
