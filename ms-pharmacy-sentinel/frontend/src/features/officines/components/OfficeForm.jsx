import React, { useState } from 'react';
import { request } from '../../../shared/api/request';
import { directory, endpoint, officeLink, officeApi } from '../paths';

export default function OfficeForm({ token, office }) {
  const [pending, setPending] = useState(false);
  const [error, setError] = useState('');
  const cancel = office ? officeLink(office.code) : directory;

  async function submit(event) {
    event.preventDefault();
    const fields = Object.fromEntries(new FormData(event.currentTarget));
    const data = {
      ...fields,
      code: office?.code || fields.code,
      communeCode: fields.communeCode.trim() || null,
      phone: fields.phone.trim() || null,
      latitude: Number(fields.latitude),
      longitude: Number(fields.longitude),
    };
    setPending(true);
    setError('');
    try {
      const saved = await request(office ? officeApi(office.code) : endpoint,
        { token, method: office ? 'PUT' : 'POST', data });
      window.location.assign(officeLink(saved.code));
    } catch (failure) {
      setError(failure.message);
      setPending(false);
    }
  }

  return <form className="office-form" onSubmit={submit}>
    <fieldset disabled={pending}>
      <legend>Identification et contact</legend>
      <div className="form-grid">
        <label>Code officine<input name="code" defaultValue={office?.code} required readOnly={!!office} maxLength={64} pattern="[A-Za-z0-9_\-]+" placeholder="Ex. RAB-001" /></label>
        <label>Nom de l’officine<input name="name" defaultValue={office?.name} required maxLength={160} /></label>
        <label>Adresse<input name="address" defaultValue={office?.address} required maxLength={255} /></label>
        <label>Téléphone <small>(facultatif)</small><input name="phone" defaultValue={office?.phone} type="tel" maxLength={32} /></label>
      </div>
    </fieldset>
    <fieldset disabled={pending}>
      <legend>Territoire et coordonnées GPS</legend>
      <p className="hint">Exemple de codes du référentiel de démonstration : RAB et RABAT-SALE-KENITRA.</p>
      <div className="form-grid territory">
        <label>Code province<input name="provinceCode" defaultValue={office?.provinceCode} required maxLength={32} /></label>
        <label>Code région<input name="regionCode" defaultValue={office?.regionCode} required maxLength={32} /></label>
        <label>Code commune <small>(facultatif)</small><input name="communeCode" defaultValue={office?.communeCode} maxLength={32} /></label>
        <label>Latitude<input type="number" name="latitude" defaultValue={office?.latitude} min="-90" max="90" step="any" required /></label>
        <label>Longitude<input type="number" name="longitude" defaultValue={office?.longitude} min="-180" max="180" step="any" required /></label>
      </div>
    </fieldset>
    {error && <p className="feedback error" role="alert">{error}</p>}
    <div className="panel-footer actions">
      <a className="button secondary" href={cancel}>Annuler</a>
      <button className="button primary" disabled={pending}>{pending ? 'Enregistrement…' : office ? 'Enregistrer les modifications' : 'Créer l’officine'}</button>
    </div>
  </form>;
}
