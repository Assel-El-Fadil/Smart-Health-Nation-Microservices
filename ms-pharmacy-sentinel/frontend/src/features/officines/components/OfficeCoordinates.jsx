import React, { lazy, Suspense, useId, useRef, useState } from 'react';
import Button from '../../../shared/ui/Button';
import Icon from '../../../shared/ui/Icon';
import { validateOfficeCoordinates } from '../coordinates';
import './office-coordinates.css';

const OfficeCoordinatesMap = lazy(() => import('./OfficeCoordinatesMap'));

export default function OfficeCoordinates({ values, onChange, showErrors, disabled }) {
  const fieldsId = useId();
  const [touched, setTouched] = useState({});
  const [recenter, setRecenter] = useState(true);
  const [resetVersion, setResetVersion] = useState(0);
  const [locating, setLocating] = useState(false);
  const [locationError, setLocationError] = useState('');
  const requestId = useRef(0);
  const { errors, position, outsideMorocco } = validateOfficeCoordinates(values);

  function cancelLocation() {
    requestId.current += 1;
    setLocating(false);
    setLocationError('');
  }

  function place(latitude, longitude, center) {
    setRecenter(center);
    onChange({ latitude: latitude.toFixed(6), longitude: longitude.toFixed(6) });
  }

  function reset() {
    cancelLocation();
    setTouched({});
    setRecenter(true);
    setResetVersion(version => version + 1);
    onChange({ latitude: '', longitude: '' });
  }

  function locate() {
    setLocationError('');
    if (!navigator.geolocation) {
      setLocationError('La géolocalisation est indisponible dans ce navigateur.');
      return;
    }
    const id = ++requestId.current;
    setLocating(true);
    navigator.geolocation.getCurrentPosition(({ coords }) => {
      if (id !== requestId.current) return;
      setLocating(false);
      setResetVersion(version => version + 1);
      place(coords.latitude, coords.longitude, true);
    }, (failure) => {
      if (id !== requestId.current) return;
      setLocating(false);
      setLocationError(failure.code === 1
        ? 'Accès à la localisation refusé. Choisissez un point sur la carte ou saisissez les coordonnées.'
        : failure.code === 3 ? 'La recherche de votre position a expiré.' : 'Votre position est indisponible.');
    }, { timeout: 10000, maximumAge: 0 });
  }

  return <fieldset className="drawer-section" disabled={disabled} aria-labelledby="office-coordinates">
    <h3 id="office-coordinates">Coordonnées géographiques</h3>
    <div className="drawer-grid">
      {[['latitude', 'Latitude'], ['longitude', 'Longitude']].map(([name, label]) => {
        const error = (showErrors || touched[name]) && errors[name];
        const errorId = fieldsId + '-' + name;
        const markTouched = () => setTouched(current => ({ ...current, [name]: true }));
        return <label key={name}>{label} <span className="drawer-required">*</span>
          <input name={name} inputMode="decimal" required value={values[name]} onBlur={markTouched} onInvalid={markTouched}
            aria-invalid={Boolean(error)} aria-describedby={error ? errorId : undefined}
            onChange={event => {
              cancelLocation();
              setRecenter(true);
              onChange({ ...values, [name]: event.target.value });
            }} />
          {error && <span className="coordinate-error" id={errorId}>{error}</span>}
        </label>;
      })}
      {outsideMorocco && <p className="coordinate-warning drawer-wide" role="status">Ces coordonnées semblent situées hors du Maroc.</p>}
      <div className="drawer-wide">
        <div className="office-map-frame" role="region" aria-label="Carte de localisation de l’officine">
          <Suspense fallback={<p className="office-map-loading" role="status">Chargement de la carte…</p>}>
            <OfficeCoordinatesMap position={position} recenter={recenter} resetVersion={resetVersion}
              disabled={disabled} onPick={(latitude, longitude) => {
                cancelLocation();
                place(latitude, longitude, false);
              }} />
          </Suspense>
        </div>
        <p className="office-map-hint">Cliquez sur la carte ou faites glisser le marqueur pour placer l’officine.</p>
        <div className="office-map-actions">
          <Button onClick={locate} disabled={disabled || locating}><Icon name="pin" />{locating ? 'Localisation…' : 'Utiliser ma position'}</Button>
          <Button onClick={reset} disabled={disabled}><Icon name="restore" />Réinitialiser la position</Button>
        </div>
        {locationError && <p className="coordinate-error" role="alert">{locationError}</p>}
      </div>
    </div>
  </fieldset>;
}

