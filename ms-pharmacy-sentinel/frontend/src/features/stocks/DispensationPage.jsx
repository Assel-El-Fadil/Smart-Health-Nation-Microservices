import React, { useState } from 'react';
import Button from '../../shared/ui/Button';
import { request } from '../../shared/api/request';
import useData from '../../shared/hooks/useData';
import { stockPath } from './stockDisplay';

function createDispensationId() {
  const bytes = crypto.getRandomValues(new Uint8Array(16));
  bytes[6] = (bytes[6] & 0x0f) | 0x40;
  bytes[8] = (bytes[8] & 0x3f) | 0x80;
  const hex = Array.from(bytes, value => value.toString(16).padStart(2, '0')).join('');
  return [hex.slice(0, 8), hex.slice(8, 12), hex.slice(12, 16), hex.slice(16, 20), hex.slice(20)].join('-');
}

export default function DispensationPage({ office, token }) {
  const stock = useData(stockPath(office), token);
  const [patient, setPatient] = useState(null);
  const [prescriptions, setPrescriptions] = useState([]);
  const [selected, setSelected] = useState('');
  const [submission, setSubmission] = useState(null);
  const [status, setStatus] = useState(null);
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  const options = { token, headers: { 'X-Pharmacy-Code': office.code } };
  const prescription = prescriptions.find(item => item.prescriptionRef === selected);
  const line = prescription?.lines[0];
  const available = stock.data?.filter(item => item.active && item.quantity > 0) || [];

  async function run(action) {
    setBusy(true);
    setError('');
    try {
      await action();
    } catch (failure) {
      setError(failure.message);
    } finally {
      setBusy(false);
    }
  }

  function identify(event) {
    event.preventDefault();
    const form = event.currentTarget;
    const cnie = new FormData(form).get('cnie').trim();
    setPatient(null);
    setPrescriptions([]);
    setSelected('');
    setSubmission(null);
    setStatus(null);
    run(async () => {
      const result = await request('/dispensation/identification', { ...options, method: 'POST', data: { cnie } });
      const items = await request('/dispensation/' + result.contextId + '/prescriptions', options);
      form.reset();
      setPatient(result);
      setPrescriptions(items);
    });
  }

  function confirm(event) {
    event.preventDefault();
    const form = new FormData(event.currentTarget);
    const data = submission || {
      dispensationId: createDispensationId(), contextId: patient.contextId, prescriptionRef: selected,
      lines: [{ lineRef: line.lineRef, medicationId: form.get('medicationId'),
        quantity: Number(form.get('quantity')), daysSupply: Number(form.get('daysSupply')) }],
    };
    setSubmission(data);
    run(async () => {
      try {
        setStatus(await request('/dispensation/confirm', { ...options, method: 'POST', data }));
      } catch (failure) {
        if ([400, 409, 422].includes(failure.status)) setSubmission(null);
        throw failure;
      }
    });
  }

  return <section className="registry-card stock-session">
    <form onSubmit={identify}>
      <label>CIN du patient<input name="cnie" required maxLength={16} autoComplete="off" /></label>
      <Button type="submit" variant="primary" disabled={busy || (submission && !status)}>Chercher les prescriptions</Button>
    </form>
    {error && <p role="alert">{error}</p>}
    {stock.error && <p role="alert">{stock.error}</p>}
    {patient && <>
      <p>AMO à l’identification : {patient.droitsOuverts ? 'droits ouverts' : 'droits fermés'}.</p>
      {!prescriptions.length && <p>Aucune prescription active.</p>}
      {!!prescriptions.length && <label>Prescription active
        <select value={selected} disabled={busy || !!submission} onChange={event => setSelected(event.target.value)}>
          <option value="">Sélectionner une prescription</option>
          {prescriptions.map(item => <option key={item.prescriptionRef} value={item.prescriptionRef}>
            {item.lines[0].name} · {item.prescriptionRef}
          </option>)}
        </select>
      </label>}
    </>}
    {line && !status && <form key={selected} onSubmit={confirm}>
      {line.dosage && <p>{line.dosage}</p>}
      {line.prescribedQuantity != null && <p>Quantité prescrite : {line.prescribedQuantity} {line.unit}</p>}
      <fieldset disabled={busy || !!submission}>
        <label>Médicament réellement remis
          <select name="medicationId" required>
            <option value="">Sélectionner le produit de l’officine</option>
            {available.map(item => <option key={item.medicationId} value={item.medicationId}>
              {item.name} · {item.code} · {item.quantity} en stock
            </option>)}
          </select>
        </label>
        <label>Quantité remise<input name="quantity" type="number" required min="1" step="1"
          max={line.prescribedQuantity == null ? undefined : Math.floor(line.prescribedQuantity)} /></label>
        <label>Jours de traitement<input name="daysSupply" type="number" required min="1" step="1" /></label>
      </fieldset>
      <Button type="submit" variant="primary" disabled={busy || (!submission && !available.length)}>
        {submission ? 'Vérifier ou reprendre cette confirmation' : 'Confirmer la remise'}
      </Button>
    </form>}
    {status && <div aria-live="polite">
      <p>{status.publication === 'PUBLIEE' ? 'Événement publié sur Kafka.' : 'Remise enregistrée. Publication en attente.'}</p>
      <Button type="button" disabled={busy || status.publication === 'PUBLIEE'}
        onClick={() => run(async () => setStatus(await request('/dispensation/' + status.dispensationId, options)))}>
        Actualiser la publication
      </Button>
    </div>}
  </section>;
}
