import React, { useState } from 'react';
import Button from './Button';
import DataFeedback from './DataFeedback';
import FormDrawer from './FormDrawer';
import Icon from './Icon';
import StatusBadge from './StatusBadge';
import { request } from '../api/request';
import '../styles/record-detail.css';

export function DetailSection({ title, fields, children }) {
  return <section className="record-section">
    <h3>{title}</h3>
    {fields && <dl className="record-fields">
      {fields.map(([label, value, wide]) => <div key={label} className={wide ? 'record-wide' : undefined}>
        <dt>{label}</dt><dd>{value ?? '—'}</dd>
      </div>)}
    </dl>}
    {children}
  </section>;
}

export default function RecordDetailDrawer({
  title, state, record, setRecord, icon, name, reference, statusLabel, closeHref, editHref,
  deactivatePath, deactivateDescription, token, children,
}) {
  const [confirm, setConfirm] = useState(false);
  const [pending, setPending] = useState(false);
  const [error, setError] = useState('');
  const detail = record || state.data;

  async function deactivate() {
    setPending(true);
    setError('');
    try {
      setRecord(await request(deactivatePath, { token, method: 'PUT' }));
      setConfirm(false);
    } catch (failure) {
      setError(failure.message);
    } finally {
      setPending(false);
    }
  }

  return <FormDrawer title={title} closeHref={closeHref}>
    <div className="drawer-form">
      <div className="drawer-body record-body">
        <DataFeedback state={state} />
        {detail && <>
          <div className="record-summary">
            <span className="record-icon"><Icon name={icon} /></span>
            <div className="record-identity"><h3>{name}</h3><code>{reference}</code></div>
            <StatusBadge enabled={detail.active} positive={statusLabel[0]} negative={statusLabel[1]} />
          </div>
          {children}
        </>}
      </div>
      {confirm && <section className="record-confirm" aria-label="Confirmation de désactivation">
            <strong>Confirmer la désactivation ?</strong>
            <p>{deactivateDescription}</p>
            {error && <p className="error" role="alert">{error}</p>}
            <div className="record-confirm-actions">
              <Button disabled={pending} onClick={() => { setConfirm(false); setError(''); }}>Annuler</Button>
              <Button className="record-danger" disabled={pending} onClick={deactivate}>{pending ? 'Désactivation…' : 'Confirmer la désactivation'}</Button>
            </div>
      </section>}
      <footer className="drawer-footer record-footer">
        {detail?.active && !confirm && <Button className="record-danger" onClick={() => setConfirm(true)}><Icon name="power" /> Désactiver</Button>}
        <div>
          <Button href={closeHref}>Fermer</Button>
          {detail && <Button href={editHref} variant="primary"><Icon name="edit" /> Modifier</Button>}
        </div>
      </footer>
    </div>
  </FormDrawer>;
}
