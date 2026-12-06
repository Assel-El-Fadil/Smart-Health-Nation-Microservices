import React, { useEffect, useState } from 'react';
import AdminLayout from '../../../shared/layout/PharmacyAdminLayout';
import { request } from '../../../shared/api/request';
import Button from '../../../shared/ui/Button';
import Icon from '../../../shared/ui/Icon';
import StatusBadge from '../../../shared/ui/StatusBadge';

const base = '/shortages';
const headers = code => ({ 'X-Pharmacy-Code': code });

export default function PharmacistShortagesPage({ token }) {
  const [offices, setOffices] = useState([]);
  const [office, setOffice] = useState('');
  const [reports, setReports] = useState([]);
  const [availability, setAvailability] = useState('OUT_OF_STOCK');
  const [medicationSystem, setMedicationSystem] = useState('urn:demo:medications');
  const [medicationCode, setMedicationCode] = useState('');
  const [loading, setLoading] = useState(true);
  const [pending, setPending] = useState(false);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');

  useEffect(() => {
    request('/me/pharmacies', { token }).then(list => {
      setOffices(list);
      if (list.length === 1) setOffice(list[0].code);
    }).catch(failure => setError(failure.message)).finally(() => setLoading(false));
  }, [token]);

  useEffect(() => {
    if (!office) { setReports([]); return; }
    let active = true;
    request(`${base}?limit=100`, { token, extraHeaders: headers(office) })
      .then(data => { if (active) { setReports(data); setError(''); } })
      .catch(failure => { if (active) setError(failure.message); });
    return () => { active = false; };
  }, [token, office]);

  async function submit(event) {
    event.preventDefault(); setPending(true); setError(''); setNotice('');
    try {
      const created = await request(base, { token, method: 'POST', extraHeaders: headers(office), data: {
        medicationSystem: medicationSystem.trim(), medicationCode: medicationCode.trim(), availability,
      } });
      setNotice(`Signalement enregistré : ${created.status === 'REPORTED' ? 'actif' : created.status}.`);
      setMedicationCode('');
      setReports(current => [created, ...current]);
    } catch (failure) { setError(failure.message); }
    finally { setPending(false); }
  }

  async function resolve(id) {
    setPending(true); setError(''); setNotice('');
    try {
      const updated = await request(`${base}/${id}/resolve`, { token, method: 'POST', extraHeaders: headers(office) });
      setReports(current => current.map(report => report.id === id ? updated : report));
      setNotice('Signalement marqué comme résolu.');
    } catch (failure) { setError(failure.message); }
    finally { setPending(false); }
  }

  return <AdminLayout compact title="Mes signalements de rupture"
    subtitle="Déclarer une disponibilité faible ou une rupture et suivre les signalements de votre officine.">
    <section className="safety-panel">
      <div className="safety-panel-heading"><div><h2>Officine de travail</h2><p>Votre sélection est vérifiée par le service à partir de vos affectations.</p></div></div>
      {loading ? <p className="feedback" role="status">Chargement des officines…</p>
        : offices.length === 0 ? <p className="safety-feedback error">Aucune officine active n’est associée à votre compte.</p>
          : <label className="safety-office-select">Officine<select value={office} onChange={event => setOffice(event.target.value)}>
            {offices.map(item => <option key={item.code} value={item.code}>{item.name} · {item.code}</option>)}
          </select></label>}
    </section>

    <section className="safety-panel">
      <div className="safety-panel-heading"><div><h2>Nouveau signalement</h2><p>Le médicament est identifié par le système et le code du référentiel.</p></div></div>
      <form className="safety-form-grid" onSubmit={submit}>
        <label>Système médicament<input required maxLength="255" value={medicationSystem} onChange={event => setMedicationSystem(event.target.value)} /></label>
        <label>Code médicament<input required maxLength="128" value={medicationCode} onChange={event => setMedicationCode(event.target.value)} placeholder="Code du référentiel" /></label>
        <label>Disponibilité<select value={availability} onChange={event => setAvailability(event.target.value)}>
          <option value="OUT_OF_STOCK">Rupture de stock</option><option value="LOW_STOCK">Stock faible</option>
        </select></label>
        <Button type="submit" variant="primary" disabled={!office || pending}><Icon name="plus" />{pending ? 'Enregistrement…' : 'Déclarer'}</Button>
      </form>
    </section>

    {notice && <p className="safety-feedback success" role="status">{notice}</p>}
    {error && <p className="safety-feedback error" role="alert">{error}</p>}
    <section className="registry-section">
      <div className="registry-section-title"><h2>Historique de l’officine</h2><span>{reports.length} signalement(s)</span></div>
      <div className="registry-card registry-table-scroll"><table className="registry-table registry-table-compact safety-table">
        <thead><tr><th>Médicament</th><th>Disponibilité</th><th>État</th><th>Déclaré le</th><th>Résolu le</th><th>Action</th></tr></thead>
        <tbody>{reports.map(report => <tr key={report.id}>
          <td><code>{report.medicationCode}</code><small>{report.medicationSystem}</small></td>
          <td>{report.availability === 'OUT_OF_STOCK' ? 'Rupture' : 'Stock faible'}</td>
          <td><StatusBadge enabled={report.status === 'REPORTED'} positive="Actif" negative="Résolu" /></td>
          <td>{formatDate(report.reportedAt)}</td><td>{formatDate(report.resolvedAt)}</td>
          <td>{report.status === 'REPORTED' && <Button variant="text" disabled={pending} onClick={() => resolve(report.id)}>Marquer résolu</Button>}</td>
        </tr>)}</tbody>
      </table>{!reports.length && office && <p className="feedback">Aucun signalement pour cette officine.</p>}</div>
    </section>
  </AdminLayout>;
}

function formatDate(value) {
  return value ? new Date(value).toLocaleString('fr-MA') : '—';
}
