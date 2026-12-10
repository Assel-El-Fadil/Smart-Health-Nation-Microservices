import React, { useState } from 'react';
import AdminLayout from '../../../shared/layout/PharmacyAdminLayout';
import useData from '../../../shared/hooks/useData';
import Button from '../../../shared/ui/Button';
import DataFeedback from '../../../shared/ui/DataFeedback';
import Icon from '../../../shared/ui/Icon';
import { callApi, errorMessage, regionLabels } from '../api';
import '../collecte.css';

const number = new Intl.NumberFormat('fr-MA', { maximumFractionDigits: 2 });
const types = {
  SALES_SPIKE: ['Pic de ventes', 'Ventes de la semaine (boîtes)'],
  SHORTAGE_CLUSTER: ['Ruptures groupées', 'Officines en rupture'],
  MISSING_REPORTS: ['Collecte manquante', 'Participation (%)'],
};
const statuses = { NEW: 'Nouveau', DISMISSED: 'Classé sans suite', ESCALATED: 'Transmis aux alertes' };

export default function SignalsPage({ token }) {
  const [status, setStatus] = useState('NEW');
  const [region, setRegion] = useState('');
  const [revision, setRevision] = useState(0);
  const [pending, setPending] = useState(false);
  const [message, setMessage] = useState(null);
  const params = new URLSearchParams({ limit: '200', r: String(revision) });
  if (status) params.set('status', status);
  if (region) params.set('region', region);
  const signals = useData(`/surveillance/signals?${params}`, token);

  async function act(path, data, success) {
    setPending(true); setMessage(null);
    const response = await callApi(path, { token, method: 'POST', data });
    setPending(false);
    setMessage(response.ok ? ['success', success(response.body)] : ['error', errorMessage(response)]);
    setRevision(value => value + 1);
  }

  function runDetection() {
    act('/surveillance/run', undefined, body =>
      `Détection lancée pour le ${body.referenceDay} : ${body.created} nouveau(x) signal(aux), ${body.candidates - body.created} déjà connu(s).`);
  }

  function dismiss(signal) {
    const note = window.prompt('Motif du classement sans suite (obligatoire) :');
    if (note === null) return;
    act(`/surveillance/signals/${signal.id}/dismiss`, { note }, () => 'Signal classé sans suite.');
  }

  function escalate(signal) {
    const note = window.prompt('Commentaire pour le module d’alertes (optionnel) :', '');
    if (note === null) return;
    act(`/surveillance/signals/${signal.id}/escalate`, { note }, () => 'Signal transmis au module d’alertes pour validation.');
  }

  return <AdminLayout compact title="Signaux sanitaires"
    subtitle="Écarts statistiques détectés sur les ventes, les ruptures et la collecte. À examiner avant toute alerte."
    action={<Button variant="primary" onClick={runDetection} disabled={pending}><Icon name="warning" />Lancer la détection</Button>}>
    <div className="safety-disclaimer"><Icon name="warning" /> Un signal n’est pas une épidémie confirmée : il ne devient une alerte qu’après validation humaine.</div>
    <form className="safety-filter-card collecte-filters" onSubmit={event => event.preventDefault()}>
      <label>Statut<select value={status} onChange={event => setStatus(event.target.value)}>
        <option value="">Tous</option>
        {Object.entries(statuses).map(([value, label]) => <option key={value} value={value}>{label}</option>)}
      </select></label>
      <label>Région<select value={region} onChange={event => setRegion(event.target.value)}>
        <option value="">Toutes</option>
        {Object.entries(regionLabels).map(([value, label]) => <option key={value} value={value}>{label}</option>)}
      </select></label>
    </form>
    {message && <p className={`safety-feedback ${message[0]}`} role="status">{message[1]}</p>}
    <section className="registry-section"><div className="registry-card">
      <DataFeedback state={signals} />
      {signals.data && (signals.data.length ? <div className="registry-table-scroll">
        <table className="registry-table registry-table-compact safety-table">
          <thead><tr><th>Type</th><th>Région</th><th>Objet</th><th>Période</th><th>Observé / attendu</th><th>Score</th><th>Statut</th><th></th></tr></thead>
          <tbody>{signals.data.map(signal => {
            const [label, measure] = types[signal.type] || [signal.type, ''];
            return <tr key={signal.id}>
              <td><strong>{label}</strong><small>{measure}</small></td>
              <td>{signal.regionLabel}</td>
              <td>{signal.subject ? <code>{signal.subject.split('|').pop()}</code> : '—'}</td>
              <td>{signal.periodStart} → {signal.periodEnd}</td>
              <td>{number.format(signal.observed)} / {number.format(signal.expected)}</td>
              <td>{number.format(signal.score)}</td>
              <td><span className={`safety-status ${signal.status === 'ESCALATED' ? 'accepted' : signal.status === 'DISMISSED' ? 'rejected' : ''}`}>
                {statuses[signal.status]}</span>{signal.reviewNote && <small>{signal.reviewNote}</small>}</td>
              <td>{signal.status === 'NEW' && <div className="collecte-row-actions">
                <Button onClick={() => escalate(signal)} disabled={pending}>Transmettre</Button>
                <Button onClick={() => dismiss(signal)} disabled={pending}>Classer</Button>
              </div>}</td>
            </tr>;
          })}</tbody>
        </table></div> : <p className="feedback">Aucun signal pour ces filtres.</p>)}
    </div></section>
  </AdminLayout>;
}
