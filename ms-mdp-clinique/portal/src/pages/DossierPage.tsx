import React from 'react';
import {
  AlertTriangle,
  FileText,
  HeartPulse,
  Pill,
  Stethoscope,
  User,
} from 'lucide-react';

export const DossierPage: React.FC = () => {
  return (
    <div className="view-container">
      <section className="section-hero">
        <div className="hero-badge">
          <HeartPulse size={12} /> Espace Patient · Lecture Seule
        </div>
        <h2>Mon Dossier Médical Partagé (DPI)</h2>
        <p>
          Consultez votre identité INS, vos allergies, antécédents médicaux, consultations,
          prescriptions et documents attachés via <code>GET /fhir/v1/mdp/Patient/{'{id}'}/$everything</code>.
        </p>
      </section>

      <section className="card">
        <div className="card-header">
          <h3 className="card-title">
            <User size={18} /> Identité &amp; Couverture AMO
          </h3>
          <span className="status-pill">En attente de données</span>
        </div>
        <div className="empty-state">
          Aucune donnée patient chargée pour le moment. L&apos;intégration avec l&apos;API FHIR{' '}
          <code>$everything</code> sera activée en Phase 4b.
        </div>
      </section>

      <div className="card-grid">
        <section className="card">
          <div className="card-header">
            <h3 className="card-title">
              <AlertTriangle size={18} /> Allergies &amp; Antécédents
            </h3>
          </div>
          <div className="empty-state">
            Allergies (<code>AllergyIntolerance</code>) et conditions chroniques (
            <code>Condition</code>) s&apos;afficheront ici.
          </div>
        </section>

        <section className="card">
          <div className="card-header">
            <h3 className="card-title">
              <Stethoscope size={18} /> Consultations
            </h3>
          </div>
          <div className="empty-state">
            Historique des visites (<code>Encounter</code>), constantes et actes médicaux.
          </div>
        </section>

        <section className="card">
          <div className="card-header">
            <h3 className="card-title">
              <Pill size={18} /> Prescriptions
            </h3>
          </div>
          <div className="empty-state">
            Ordonnances (<code>MedicationRequest</code>) et dispensations en pharmacie.
          </div>
        </section>

        <section className="card">
          <div className="card-header">
            <h3 className="card-title">
              <FileText size={18} /> Documents attachés
            </h3>
          </div>
          <div className="empty-state">
            Comptes rendus PDF et résultats de laboratoire (<code>DocumentReference</code>).
          </div>
        </section>
      </div>
    </div>
  );
};
