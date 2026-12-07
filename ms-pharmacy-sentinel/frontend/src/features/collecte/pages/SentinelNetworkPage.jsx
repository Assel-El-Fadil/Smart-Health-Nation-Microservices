import React, { useState } from 'react';
import AdminLayout from '../../../shared/layout/PharmacyAdminLayout';
import useData from '../../../shared/hooks/useData';
import Button from '../../../shared/ui/Button';
import DataFeedback from '../../../shared/ui/DataFeedback';
import KpiStrip from '../../../shared/ui/KpiStrip';
import { callApi, errorMessage, regionLabels } from '../api';
import '../collecte.css';

const statusLabels = { ACCEPTED: 'Reçues', REJECTED: 'Rejetées', PENDING: 'En attente' };

function yesterday() {
  const day = new Date();
  day.setDate(day.getDate() - 1);
  return day.toLocaleDateString('sv-SE');
}

/** Which active offices belong to the sentinel network, and which of them sent their sales for a day. */
export default function SentinelNetworkPage({ token }) {
  const [day, setDay] = useState(yesterday);
  const [revision, setRevision] = useState(0);
  const [pending, setPending] = useState('');
  const [failure, setFailure] = useState('');
  const offices = useData(`/pharmacies?active=true&r=${revision}`, token);
  const members = useData(`/sentinel-network?r=${revision}`, token);
  const batches = useData(`/sales/imports?date=${day}&r=${revision}`, token);

  const enrolled = new Set((members.data || []).map(member => member.pharmacyCode));
  const batchByOffice = Object.fromEntries((batches.data || [])
    .sort((a, b) => (a.status === 'ACCEPTED' ? 1 : 0) - (b.status === 'ACCEPTED' ? 1 : 0))
    .map(batch => [batch.pharmacyCode, batch]));
  const reporting = [...enrolled].filter(code => batchByOffice[code]?.status === 'ACCEPTED').length;

  async function toggle(code) {
    setPending(code); setFailure('');
    const response = await callApi(`/pharmacies/${encodeURIComponent(code)}/sentinel`,
      { token, method: enrolled.has(code) ? 'DELETE' : 'PUT' });
    setPending('');
    if (!response.ok) setFailure(errorMessage(response));
    setRevision(value => value + 1);
  }

  return <AdminLayout compact title="Réseau sentinelle"
    subtitle="Officines inscrites à la collecte quotidienne des ventes et suivi de leurs envois.">
    <KpiStrip items={[
      ['Officines actives', offices.data?.length || 0],
      ['Officines sentinelles', enrolled.size],
      [`Envois reçus le ${day}`, reporting],
      ['Participation (%)', enrolled.size ? Math.round((100 * reporting) / enrolled.size) : 0],
    ]} />
    <form className="safety-filter-card collecte-filters" onSubmit={event => event.preventDefault()}>
      <label>Jour de collecte<input type="date" value={day} onChange={event => setDay(event.target.value)} /></label>
    </form>
    {failure && <p className="safety-feedback error" role="alert">{failure}</p>}
    <section className="registry-section"><div className="registry-card">
      <DataFeedback state={offices} />
      {offices.data && <div className="registry-table-scroll">
        <table className="registry-table registry-table-compact safety-table">
          <thead><tr><th>Officine</th><th>Région</th><th>Réseau sentinelle</th><th>Ventes du {day}</th><th></th></tr></thead>
          <tbody>{offices.data.map(office => {
            const batch = batchByOffice[office.code];
            const member = enrolled.has(office.code);
            return <tr key={office.code}>
              <td><strong>{office.name}</strong><code>{office.code}</code></td>
              <td>{regionLabels[office.regionCode] || office.regionCode}</td>
              <td><span className={`safety-status ${member ? 'accepted' : ''}`}>{member ? 'Inscrite' : 'Non inscrite'}</span></td>
              <td>{batch ? <span className={`safety-status ${batch.status.toLowerCase()}`}>{statusLabels[batch.status]}</span>
                : member ? <span className="safety-status rejected">Aucun envoi</span> : '—'}</td>
              <td><Button onClick={() => toggle(office.code)} disabled={pending === office.code}>
                {member ? 'Retirer' : 'Inscrire'}</Button></td>
            </tr>;
          })}</tbody>
        </table></div>}
    </div></section>
  </AdminLayout>;
}
