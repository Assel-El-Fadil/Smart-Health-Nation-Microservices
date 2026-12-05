import React, { useState } from 'react';
import Status from '../components/Status';
import MapLink from '../components/MapLink';
import DataFeedback from '../../../shared/ui/DataFeedback';
import useData from '../../../shared/hooks/useData';
import { request } from '../../../shared/api/request';
import { directory, officeApi, officeLink } from '../paths';
import OfficinesLayout from '../components/OfficinesLayout';

export default function DetailPage({ code, token }) {
  const state = useData(officeApi(code), token);
  const [updated, setUpdated] = useState(null);
  const [confirm, setConfirm] = useState(false);
  const [pending, setPending] = useState(false);
  const [error, setError] = useState('');
  const office = updated || state.data;

  async function deactivate() {
    setPending(true);
    setError('');
    try {
      setUpdated(await request(officeApi(code) + '/deactivation', { token, method: 'PUT' }));
      setConfirm(false);
    } catch (failure) {
      setError(failure.message);
    } finally {
      setPending(false);
    }
  }

  return <OfficinesLayout title={office?.name || 'Fiche officine'} subtitle={office?.code || 'Répertoire des officines'}
    action={office && <a className="button primary hero-action" href={officeLink(code) + '/modifier'}>Modifier la fiche</a>}>
    <a className="back" href={directory}>← Retour aux officines</a>
    <section className="panel">
      <div className="panel-heading"><h2>Informations de l’officine</h2>{office && <Status active={office.active} />}</div>
      <DataFeedback state={state} />
      {office && <>
        <dl className="details">
          {[['Adresse', office.address], ['Téléphone', office.phone], ['Région', office.regionCode],
            ['Province', office.provinceCode], ['Commune', office.communeCode],
            ['Coordonnées GPS', `${office.latitude}, ${office.longitude}`]].map(([label, value]) =>
              <div key={label}><dt>{label}</dt><dd>{value || '—'}</dd></div>)}
        </dl>
        <div className="panel-footer"><MapLink office={office} />
          {office.active && !confirm && <button className="button danger" onClick={() => setConfirm(true)}>Désactiver</button>}
        </div>
        {confirm && <div className="confirmation">
          <p>Confirmer la désactivation ? L’officine restera consultable ici et disparaîtra de l’annuaire public.</p>
          {error && <p role="alert" className="error">{error}</p>}
          <div className="actions">
            <button className="button secondary" disabled={pending} onClick={() => setConfirm(false)}>Annuler</button>
            <button className="button danger" disabled={pending} onClick={deactivate}>{pending ? 'Désactivation…' : 'Confirmer la désactivation'}</button>
          </div>
        </div>}
      </>}
    </section>
  </OfficinesLayout>;
}
