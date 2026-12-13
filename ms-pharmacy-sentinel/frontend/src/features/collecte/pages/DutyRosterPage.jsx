import React, { useState } from 'react';
import AdminLayout from '../../../shared/layout/PharmacyAdminLayout';
import useData from '../../../shared/hooks/useData';
import Button from '../../../shared/ui/Button';
import { callApi, errorMessage } from '../api';
import '../collecte.css';

function formatDate(value) {
  return value ? new Date(value).toLocaleString('fr-MA', { dateStyle: 'medium', timeStyle: 'short' }) : '—';
}

export default function DutyRosterPage({ token }) {
  const [revision, setRevision] = useState(0);
  const [pending, setPending] = useState('');
  const [failure, setFailure] = useState('');
  const duties = useData(`/admin/duty-roster?r=${revision}`, token);
  const rows = duties.data || [];

  async function review(id, decision) {
    setPending(id); setFailure('');
    let note = '';
    if (decision === 'reject') {
      note = window.prompt('Motif du refus (obligatoire) :', '')?.trim() || '';
      if (!note) { setPending(''); return; }
    }
    try {
      const response = await callApi(`/admin/duty-roster/${id}/${decision === 'publish' ? 'publish' : 'reject'}`, {
        token, method: 'POST', data: decision === 'reject' ? { note } : {},
      });
      if (!response.ok) throw new Error(errorMessage(response));
      setRevision(value => value + 1);
    } catch (error) { setFailure(error.message); } finally { setPending(''); }
  }

  return <AdminLayout compact title="Gardes à valider" subtitle="Validez les périodes de garde proposées par les pharmacies.">
    {failure && <p className="feedback error" role="alert">{failure}</p>}
    <section className="registry-card duty-review-card">
      <header><div><h2>Propositions en attente</h2><p>Seules les gardes publiées sont visibles par les citoyens.</p></div><strong>{rows.length}</strong></header>
      {!duties.data && !duties.error && <p className="feedback">Chargement…</p>}
      {duties.error && <p className="feedback error" role="alert">{duties.error}</p>}
      {!duties.loading && duties.data && !rows.length && <p className="schedule-empty">Aucune garde en attente.</p>}
      {rows.length > 0 && <div className="duty-review-list">{rows.map(item => <article className="duty-review-row" key={item.id}>
        <div><strong>{item.pharmacyCode}</strong><span>{item.dutyType === 'WEEKEND' ? 'Week-end' : item.dutyType === 'HOLIDAY' ? 'Jour férié' : 'Exceptionnelle'}</span><small>{formatDate(item.startsAt)} → {formatDate(item.endsAt)}</small>{item.reviewNote && <p>{item.reviewNote}</p>}</div>
        <div className="collecte-actions"><Button variant="primary" disabled={Boolean(pending)} onClick={() => review(item.id, 'publish')}>{pending === item.id ? 'En cours…' : 'Publier'}</Button><Button variant="text" disabled={Boolean(pending)} onClick={() => review(item.id, 'reject')}>Refuser</Button></div>
      </article>)}</div>}
    </section>
  </AdminLayout>;
}
