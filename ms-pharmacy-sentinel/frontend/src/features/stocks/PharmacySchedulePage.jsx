import React, { useEffect, useMemo, useState } from 'react';
import { request } from '../../shared/api/request';
import useData from '../../shared/hooks/useData';
import Button from '../../shared/ui/Button';
import DataFeedback from '../../shared/ui/DataFeedback';

const days = [
  [1, 'Lundi'], [2, 'Mardi'], [3, 'Mercredi'], [4, 'Jeudi'],
  [5, 'Vendredi'], [6, 'Samedi'], [7, 'Dimanche'],
];

function emptySlot(dayOfWeek) {
  return { dayOfWeek, opensAt: '08:00', closesAt: '18:00' };
}

function formatDate(value) {
  return value ? new Date(value).toLocaleString('fr-MA', { dateStyle: 'medium', timeStyle: 'short' }) : '—';
}

function toInstant(value) {
  return value ? new Date(value).toISOString() : '';
}

export default function PharmacySchedulePage({ token, office }) {
  const [revision, setRevision] = useState(0);
  const schedule = useData(`/pharmacist/offices/${encodeURIComponent(office.code)}/schedule?r=${revision}`, token, office.code);
  const [slots, setSlots] = useState([]);
  const [duty, setDuty] = useState({ startsAt: '', endsAt: '', dutyType: 'WEEKEND', note: '' });
  const [saving, setSaving] = useState(false);
  const [notice, setNotice] = useState('');
  const [failure, setFailure] = useState('');

  useEffect(() => {
    if (schedule.data) setSlots(schedule.data.openingHours || []);
  }, [schedule.data]);

  const duties = useMemo(() => schedule.data?.duties || [], [schedule.data]);
  const pendingDuties = duties.filter(item => item.status === 'PENDING');

  function updateSlot(index, field, value) {
    setSlots(current => current.map((slot, position) => position === index ? { ...slot, [field]: value } : slot));
  }

  function addSlot(dayOfWeek) {
    setSlots(current => [...current, emptySlot(dayOfWeek)]);
  }

  function removeSlot(index) {
    setSlots(current => current.filter((_, position) => position !== index));
  }

  async function saveHours(event) {
    event.preventDefault(); setSaving(true); setNotice(''); setFailure('');
    try {
      await request(`/pharmacist/offices/${encodeURIComponent(office.code)}/schedule/opening-hours`, {
        token, method: 'PUT', data: { slots }, headers: { 'X-Pharmacy-Code': office.code },
      });
      setRevision(value => value + 1); setNotice('Vos horaires habituels ont été enregistrés.');
    } catch (error) { setFailure(error.message); } finally { setSaving(false); }
  }

  async function proposeDuty(event) {
    event.preventDefault(); setSaving(true); setNotice(''); setFailure('');
    try {
      await request(`/pharmacist/offices/${encodeURIComponent(office.code)}/schedule/duties`, {
        token, method: 'POST', data: { ...duty, startsAt: toInstant(duty.startsAt), endsAt: toInstant(duty.endsAt) },
        headers: { 'X-Pharmacy-Code': office.code },
      });
      setDuty({ startsAt: '', endsAt: '', dutyType: 'WEEKEND', note: '' });
      setRevision(value => value + 1); setNotice('La garde a été proposée. Elle sera visible au citoyen après validation.');
    } catch (error) { setFailure(error.message); } finally { setSaving(false); }
  }

  async function cancelDuty(id) {
    setSaving(true); setNotice(''); setFailure('');
    try {
      await request(`/pharmacist/offices/${encodeURIComponent(office.code)}/schedule/duties/${id}`, {
        token, method: 'DELETE', headers: { 'X-Pharmacy-Code': office.code },
      });
      setRevision(value => value + 1); setNotice('La proposition a été annulée.');
    } catch (error) { setFailure(error.message); } finally { setSaving(false); }
  }

  return <>
    <DataFeedback state={schedule} />
    {notice && <p className="schedule-feedback success" role="status">{notice}</p>}
    {failure && <p className="schedule-feedback error" role="alert">{failure}</p>}
    {schedule.data && <>
      <section className="registry-card schedule-card">
        <header><div><h2>Horaires habituels</h2><p>Ces horaires sont publiés avec la pharmacie. Laissez un jour vide si vous êtes fermé.</p></div><span className="schedule-timezone">{schedule.data.timezone}</span></header>
        <form onSubmit={saveHours}>
          <div className="schedule-days">{days.map(([day, label]) => <div className="schedule-day" key={day}>
            <div className="schedule-day-heading"><strong>{label}</strong><Button type="button" variant="text" onClick={() => addSlot(day)}>Ajouter un créneau</Button></div>
            {slots.map((slot, index) => slot.dayOfWeek === day && <div className="schedule-slot" key={`${day}-${index}`}>
              <input type="time" aria-label={`${label} ouverture`} value={slot.opensAt?.slice(0, 5) || ''} onChange={event => updateSlot(index, 'opensAt', event.target.value)} required />
              <span>à</span>
              <input type="time" aria-label={`${label} fermeture`} value={slot.closesAt?.slice(0, 5) || ''} onChange={event => updateSlot(index, 'closesAt', event.target.value)} required />
              <Button type="button" variant="text" onClick={() => removeSlot(index)}>Supprimer</Button>
            </div>)}
            {!slots.some(slot => slot.dayOfWeek === day) && <small className="schedule-closed">Fermé</small>}
          </div>)}</div>
          <Button type="submit" variant="primary" disabled={saving}>Enregistrer les horaires</Button>
        </form>
      </section>
      <section className="registry-card schedule-card">
        <header><div><h2>Proposer une garde</h2><p>Une garde doit être validée par l’administration avant d’apparaître dans le portail citoyen.</p></div></header>
        <form className="schedule-duty-form" onSubmit={proposeDuty}>
          <label>Début<input type="datetime-local" required value={duty.startsAt} onChange={event => setDuty({ ...duty, startsAt: event.target.value })} /></label>
          <label>Fin<input type="datetime-local" required value={duty.endsAt} onChange={event => setDuty({ ...duty, endsAt: event.target.value })} /></label>
          <label>Type<select value={duty.dutyType} onChange={event => setDuty({ ...duty, dutyType: event.target.value })}><option value="WEEKEND">Week-end</option><option value="HOLIDAY">Jour férié</option><option value="EMERGENCY">Exceptionnelle</option></select></label>
          <label className="schedule-note">Note (facultative)<textarea maxLength="500" value={duty.note} onChange={event => setDuty({ ...duty, note: event.target.value })} /></label>
          <Button type="submit" variant="primary" disabled={saving}>Proposer la garde</Button>
        </form>
        <h3>Mes propositions</h3>
        {!duties.length && <p className="schedule-empty">Aucune proposition de garde.</p>}
        {duties.length > 0 && <div className="schedule-duty-list">{duties.map(item => <div className="schedule-duty" key={item.id}>
          <div><strong>{item.dutyType === 'WEEKEND' ? 'Week-end' : item.dutyType === 'HOLIDAY' ? 'Jour férié' : 'Exceptionnelle'}</strong><span>{formatDate(item.startsAt)} → {formatDate(item.endsAt)}</span>{item.reviewNote && <small>{item.reviewNote}</small>}</div>
          <div><span className={`schedule-status ${item.status.toLowerCase()}`}>{item.status === 'PENDING' ? 'En attente' : item.status === 'PUBLISHED' ? 'Publiée' : item.status === 'REJECTED' ? 'Refusée' : 'Annulée'}</span>{item.status === 'PENDING' && <Button type="button" variant="text" disabled={saving} onClick={() => cancelDuty(item.id)}>Annuler</Button>}</div>
        </div>)}</div>}
        {pendingDuties.length > 0 && <p className="schedule-hint">{pendingDuties.length} proposition(s) en attente de validation administrative.</p>}
      </section>
    </>}
  </>;
}
