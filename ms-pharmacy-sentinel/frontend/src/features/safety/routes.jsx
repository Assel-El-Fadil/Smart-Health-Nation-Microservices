import React from 'react';
import AdminLayout from '../../shared/layout/PharmacyAdminLayout';
import SessionRequired from '../../shared/auth/SessionRequired';
import { getAccessToken, getTokenClaims } from '../../shared/auth/session';
import ConsolidationPage from './pages/ConsolidationPage';
import PharmacistShortagesPage from './pages/PharmacistShortagesPage';
import PharmacovigilancePage from './pages/PharmacovigilancePage';
import { adminConsolidation, pharmacistPharmacovigilance, pharmacistShortages } from './paths';
import './safety.css';

export default function renderSafetyRoute(path) {
  const routes = {
    [adminConsolidation]: { role: 'ADMIN_PHARMACIE', label: 'Administration pharmacie', title: 'Consolidation territoriale des ruptures' },
    [pharmacistShortages]: { role: 'PHARMACIEN', label: 'Pharmacien', title: 'Mes signalements de rupture' },
    [pharmacistPharmacovigilance]: { role: 'PHARMACIEN', label: 'Pharmacien', title: 'Pharmacovigilance' },
  };
  const route = routes[path];
  if (!route) return null;
  const token = getAccessToken();
  const Page = path === adminConsolidation ? ConsolidationPage
    : path === pharmacistShortages ? PharmacistShortagesPage : PharmacovigilancePage;
  if (!token) return <AdminLayout compact title={route.title}><SessionRequired roleLabel={route.label} /></AdminLayout>;
  if (!(getTokenClaims(token).roles || []).includes(route.role)) {
    return <AdminLayout compact title={route.title}><section className="safety-notice" role="alert">
      <h2>Accès non autorisé</h2><p>Cette page exige le rôle {route.role}.</p>
    </section></AdminLayout>;
  }
  return <Page token={token} />;
}
