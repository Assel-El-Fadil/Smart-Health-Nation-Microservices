import React from 'react';
import OfficeForm from '../components/OfficeForm';
import DataFeedback from '../../../shared/ui/DataFeedback';
import useData from '../../../shared/hooks/useData';
import { directory, officeApi, officeLink } from '../paths';
import OfficinesLayout from '../components/OfficinesLayout';

export default function FormPage({ token, office, state }) {
  const editing = Boolean(state);
  return <OfficinesLayout title={editing ? 'Modifier une officine' : 'Nouvelle officine'}
    subtitle={editing ? office?.name || 'Répertoire des officines' : 'Ajoutez une fiche au répertoire du réseau.'}>
    <a className="back" href={office ? officeLink(office.code) : directory}>← {office ? 'Retour à la fiche' : 'Retour aux officines'}</a>
    <section className="panel">
      {state && <DataFeedback state={state} />}
      {(!editing || office) && <OfficeForm token={token} office={office} />}
    </section>
  </OfficinesLayout>;
}

export function EditPage({ code, token }) {
  const state = useData(officeApi(code), token);
  return <FormPage token={token} office={state.data} state={state} />;
}
