import React, { useState } from 'react';
import { request } from '../../../shared/api/request';
import useData from '../../../shared/hooks/useData';
import Button from '../../../shared/ui/Button';
import StatusBadge from '../../../shared/ui/StatusBadge';

const base = '/shortages';

export default function PharmacistShortagesPage({ token, office }) {
  const [revision, setRevision] = useState(0);
  const [pending, setPending] = useState(false);
  const [failure, setFailure] = useState('');
  const [notice, setNotice] = useState('');
  const officeCode = office.code;
  const reports = useData(`${base}?limit=100&revision=${revision}`, token, officeCode);

  async function resolveDeclared(id) {
    setPending(true);
    setFailure('');
    setNotice('');
    try {
      await request(`${base}/${id}/resolve`, { token, method: 'POST', headers: { 'X-Pharmacy-Code': officeCode } });
      setRevision(value => value + 1);
      setNotice('Ancienne déclaration marquée comme résolue.');
    } catch (error) {
      setFailure(error.message);
    } finally {
      setPending(false);
    }
  }

  return <>
    <section className="safety-panel">
      <div className="safety-panel-heading">
        <div><h2>Ruptures détectées automatiquement</h2>
          <p>Le système suit le stock de l’officine et compare chaque quantité à son seuil d’alerte.</p></div>
        <a className="button secondary" href="/pharmacien/stocks">Gérer les stocks et les seuils</a>
      </div>
      <p className="safety-contract-note">Stock à zéro : rupture. Stock positif inférieur ou égal au seuil : stock faible. Le signal se résout lorsque le stock repasse au-dessus du seuil.</p>
      {reports.loading && <p className="feedback" role="status">Chargement des ruptures…</p>}
      {reports.error && <p className="safety-feedback error" role="alert">{reports.error}</p>}
      {reports.data && !reports.data.length && <p className="feedback">Aucune rupture active ou passée pour cette officine. Initialisez le stock et définissez les seuils dans la page Stocks.</p>}
      {reports.data?.length > 0 && <div className="registry-card registry-table-scroll">
        <table className="registry-table registry-table-compact safety-table">
          <thead><tr><th>Médicament</th><th>État</th><th>Détection</th><th>Détectée le</th><th>Rétablie le</th><th>Action</th></tr></thead>
          <tbody>{reports.data.map(report => <tr key={report.id}>
            <td><code>{report.medicationCode}</code><small>{report.medicationSystem}</small></td>
            <td>{report.availability === 'OUT_OF_STOCK' ? 'Rupture (stock à zéro)' : 'Stock faible'}</td>
            <td>{report.source === 'AUTOMATIC' ? 'Automatique' : 'Déclaration antérieure'}</td>
            <td>{formatDate(report.reportedAt)}</td><td>{formatDate(report.resolvedAt)}</td>
            <td>{report.source !== 'AUTOMATIC' && report.status === 'REPORTED'
              ? <Button variant="text" disabled={pending} onClick={() => resolveDeclared(report.id)}>Marquer résolue</Button>
              : report.source === 'AUTOMATIC' && report.status === 'REPORTED' ? 'Suivi du stock' : '—'}</td>
          </tr>)}</tbody>
        </table>
      </div>}
    </section>
    {notice && <p className="safety-feedback success" role="status">{notice}</p>}
    {failure && <p className="safety-feedback error" role="alert">{failure}</p>}
  </>;
}

function formatDate(value) {
  return value ? new Date(value).toLocaleString('fr-MA') : '—';
}
