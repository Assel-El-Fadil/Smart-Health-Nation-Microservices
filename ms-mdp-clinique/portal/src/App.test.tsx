import { render, screen } from '@testing-library/react';
import { MemoryRouter, Navigate, Route, Routes } from 'react-router-dom';
import { describe, expect, it } from 'vitest';
import { Navbar } from './components/Navbar';
import { DossierPage } from './pages/DossierPage';
import { ConsentPage } from './pages/ConsentPage';

function renderAt(route: string) {
  return render(
    <MemoryRouter initialEntries={[route]}>
      <Navbar />
      <Routes>
        <Route path="/dossier" element={<DossierPage />} />
        <Route path="/consent" element={<ConsentPage />} />
        <Route path="*" element={<Navigate to="/dossier" replace />} />
      </Routes>
    </MemoryRouter>
  );
}

describe('Portal routing shell', () => {
  it('renders the blank dossier page at /dossier', () => {
    renderAt('/dossier');
    expect(screen.getByText('Mon Dossier Médical Partagé (DPI)')).toBeInTheDocument();
    expect(screen.getByText(/Aucune donnée patient chargée/i)).toBeInTheDocument();
  });

  it('renders the consent shell at /consent', () => {
    renderAt('/consent');
    expect(screen.getByText('Consentement à la recherche médicale')).toBeInTheDocument();
    expect(screen.getByLabelText('Consentement à la recherche')).not.toBeChecked();
  });

  it('redirects unknown routes to /dossier', () => {
    renderAt('/unknown');
    expect(screen.getByText('Mon Dossier Médical Partagé (DPI)')).toBeInTheDocument();
  });
});
