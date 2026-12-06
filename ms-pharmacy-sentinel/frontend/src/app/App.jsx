import React from 'react';
import SiteLayout from '../shared/layout/SiteLayout';
import renderOfficinesRoute from '../features/officines/routes';

import renderMedicationsRoute from '../features/medications/routes';
import renderSafetyRoute from '../features/safety/routes';

const renderRoutes = [renderOfficinesRoute, renderMedicationsRoute, renderSafetyRoute];

export default function App() {
  const pathname = window.location.pathname.replace(/\/$/, '');
  for (const render of renderRoutes) {
    const page = render(pathname);
    if (page) return page;
  }
  return <SiteLayout title="Page introuvable" sectionLabel="Pharmacy Sentinel" home="/">
    <a className="button primary" href="/">Retour à l’accueil</a>
  </SiteLayout>;
}
