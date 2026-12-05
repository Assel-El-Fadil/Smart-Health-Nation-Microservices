import React, { useState } from 'react';
import { Lock, LogIn } from 'lucide-react';

export const LoginPage: React.FC = () => {
  const [ins, setIns] = useState('');

  const handleSubmit = (event: React.FormEvent) => {
    event.preventDefault();
  };

  return (
    <div className="view-container">
      <section className="section-hero">
        <div className="hero-badge">
          <Lock size={12} /> Authentification G1
        </div>
        <h2>Connexion au Portail Patient</h2>
        <p>
          Accédez à votre Dossier Patient Informatisé (DPI) en lecture seule via le service
          d&apos;identité centralisé <code>ms-identite-ins</code>.
        </p>
      </section>

      <section className="card">
        <div className="card-header">
          <h3 className="card-title">
            <LogIn size={18} /> Identification par INS
          </h3>
          <span className="status-pill">Phase 4b — Connexion G1 à brancher</span>
        </div>

        <form className="form-stack" onSubmit={handleSubmit}>
          <div className="field-group">
            <label htmlFor="ins-input" className="field-label">
              Identifiant National de Santé (INS)
            </label>
            <input
              id="ins-input"
              className="field-input"
              type="text"
              placeholder="Ex. INS-0000000001"
              value={ins}
              onChange={(e) => setIns(e.target.value)}
            />
          </div>

          <button type="submit" className="btn-primary" disabled>
            <LogIn size={16} />
            Se connecter avec G1 Auth (bientôt disponible)
          </button>
        </form>
      </section>
    </div>
  );
};
