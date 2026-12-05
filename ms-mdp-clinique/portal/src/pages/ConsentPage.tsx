import React, { useState } from 'react';
import { ShieldCheck, UserCheck } from 'lucide-react';

export const ConsentPage: React.FC = () => {
  const [granted, setGranted] = useState(false);

  return (
    <div className="view-container">
      <section className="section-hero">
        <div className="hero-badge">
          <ShieldCheck size={12} /> Gouvernance des données · Loi 09-08
        </div>
        <h2>Consentement à la recherche médicale</h2>
        <p>
          Gérez votre autorisation de réutilisation pseudonymisée de votre dossier pour la
          recherche et l&apos;entraînement d&apos;IA de santé (<code>research_consent.granted</code>).
        </p>
      </section>

      <section className="card">
        <div className="card-header">
          <h3 className="card-title">
            <UserCheck size={18} /> Préférence de partage (Opt-in explicite)
          </h3>
          <span className="status-pill">Phase 4b — API consentement à brancher</span>
        </div>

        <div className="consent-row">
          <div>
            <strong>Partager mon dossier pour la recherche (Entrepôt OMOP)</strong>
            <p style={{ fontSize: '0.88rem', color: 'var(--text-muted)', marginTop: '0.25rem' }}>
              Par défaut désactivé. Ce choix n&apos;affecte ni vos soins cliniques ni vos
              remboursements AMO. Endpoint cible :{' '}
              <code>PUT /fhir/v1/mdp/patient/{'{ins}'}/research-consent</code>.
            </p>
          </div>
          <input
            type="checkbox"
            className="consent-toggle"
            aria-label="Consentement à la recherche"
            checked={granted}
            onChange={(e) => setGranted(e.target.checked)}
          />
        </div>
      </section>
    </div>
  );
};
