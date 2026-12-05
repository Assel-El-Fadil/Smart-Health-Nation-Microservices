import React, { useState } from 'react';
import { request } from '../../../shared/api/request';
import Button from '../../../shared/ui/Button';
import Icon from '../../../shared/ui/Icon';
import MapLink from './MapLink';
import { endpoint, officeLink, officeApi } from '../paths';

export default function OfficeForm({ token, office, cancel }) {
  const [pending, setPending] = useState(false);
  const [error, setError] = useState('');
  const [latitude, setLatitude] = useState(office?.latitude?.toString() ?? '');
  const [longitude, setLongitude] = useState(office?.longitude?.toString() ?? '');
  const hasCoordinates = latitude !== '' && longitude !== '' && Math.abs(Number(latitude)) <= 90 && Math.abs(Number(longitude)) <= 180;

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

  return <form className="drawer-form" onSubmit={submit}>
    <div className="drawer-body">
      <fieldset className="drawer-section" disabled={pending} aria-labelledby="office-identification">
        <h3 id="office-identification">Identification et contact</h3>
        <div className="drawer-grid">
          <label>Code officine <span className="drawer-required">*</span><input name="code" defaultValue={office?.code} required readOnly={!!office} maxLength={64} pattern="[A-Za-z0-9_\-]+" placeholder="Ex. RAB-001" /></label>
          <label>Nom de l’officine <span className="drawer-required">*</span><input name="name" defaultValue={office?.name} required maxLength={160} /></label>
          <label className="drawer-wide">Adresse <span className="drawer-required">*</span><input name="address" defaultValue={office?.address} required maxLength={255} placeholder="Numéro, rue et quartier" /></label>
          <label>Téléphone <small>(facultatif)</small><input name="phone" defaultValue={office?.phone} type="tel" maxLength={32} /></label>
        </div>
      </fieldset>
      <fieldset className="drawer-section" disabled={pending} aria-labelledby="office-administration">
        <h3 id="office-administration">Zone administrative</h3>
        <p>Exemple de codes : RABAT-SALE-KENITRA pour la région et RAB pour la province.</p>
        <div className="drawer-grid">
          <label>Code région <span className="drawer-required">*</span><input name="regionCode" defaultValue={office?.regionCode} required maxLength={32} /></label>
          <label>Code province <span className="drawer-required">*</span><input name="provinceCode" defaultValue={office?.provinceCode} required maxLength={32} /></label>
          <label>Code commune <small>(facultatif)</small><input name="communeCode" defaultValue={office?.communeCode} maxLength={32} /></label>
        </div>
      </fieldset>
      <fieldset className="drawer-section" disabled={pending} aria-labelledby="office-coordinates">
        <h3 id="office-coordinates">Coordonnées géographiques</h3>
        <div className="drawer-grid">
          <label>Latitude <span className="drawer-required">*</span><input type="number" name="latitude" value={latitude} onChange={event => setLatitude(event.target.value)} min="-90" max="90" step="any" required /></label>
          <label>Longitude <span className="drawer-required">*</span><input type="number" name="longitude" value={longitude} onChange={event => setLongitude(event.target.value)} min="-180" max="180" step="any" required /></label>
          <div className="drawer-wide drawer-coordinates">
            {hasCoordinates ? <MapLink office={{ latitude: Number(latitude), longitude: Number(longitude) }} />
              : <span><Icon name="pin" /> Saisissez les coordonnées pour ouvrir la carte.</span>}
          </div>
        </div>
      </fieldset>
    </div>
    <div className="drawer-footer">
      {error && <p className="error" role="alert">{error}</p>}
      <Button href={cancel}>Annuler</Button>
      <Button type="submit" variant="primary" disabled={pending}>{pending ? 'Enregistrement…' : office ? 'Enregistrer les modifications' : 'Créer l’officine'}</Button>
    </div>
  </form>;
}
