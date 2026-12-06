import React from 'react';
import SiteLayout from '../shared/layout/SiteLayout';
import renderOfficinesRoute from '../features/officines/routes';

import renderMedicationsRoute from '../features/medications/routes';
import StocksPage, { isPharmacistPage } from '../features/stocks/StocksPage';

const renderRoutes = [renderOfficinesRoute, renderMedicationsRoute];

export default function App() {
  const pathname = window.location.pathname.replace(/\/$/, '');
  if (isPharmacistPage(pathname)) return <StocksPage path={pathname} />;
  for (const render of renderRoutes) {
    const page = render(pathname);
    if (page) return page;
  }
  return <SiteLayout title="Page introuvable" sectionLabel="Pharmacy Sentinel" home="/">
    <a className="button primary" href="/">Retour à l’accueil</a>
  </SiteLayout>;
}
