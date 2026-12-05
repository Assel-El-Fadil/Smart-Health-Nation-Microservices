import React from 'react';
import { getAccessToken } from '../../shared/auth/session';
import SessionRequired from '../../shared/auth/SessionRequired';
import OfficinesLayout from './components/OfficinesLayout';
import ListPage from './pages/ListPage';
import DetailPage from './pages/DetailPage';
import FormPage, { EditPage } from './pages/FormPage';
import { directory, publicDirectory } from './paths';
import './officines.css';

export default function renderOfficinesRoute(path) {
  const token = getAccessToken();
  if (path === publicDirectory) return <ListPage publicPage />;
  const office = path.match(/^\/admin\/officines\/fiche\/([A-Za-z0-9_-]+)(\/modifier)?$/);

  if (!['', '/admin', directory, directory + '/nouvelle'].includes(path) && !office) {
    return null;
  }
  if (!token) return <OfficinesLayout title="Gestion des officines" subtitle="Espace Administration pharmacie"><SessionRequired roleLabel="Administrateur pharmacie" /></OfficinesLayout>;
  if (path === directory + '/nouvelle') return <FormPage token={token} />;
  if (office) return office[2] ? <EditPage token={token} code={office[1]} /> : <DetailPage token={token} code={office[1]} />;
  return <ListPage token={token} />;
}
