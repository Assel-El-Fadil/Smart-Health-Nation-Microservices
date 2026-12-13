import { LogOut } from "lucide-react";
import { logout } from "../auth/oidc";
import { getRoles } from "../auth/token";
import brandLogo from "../assets/smart-health-nation-logo.png";
import Complications from "./Complications";
import { complicationsApi } from "./api";
import "./medecin.css";

export default function MedecinComplicationsPage({ apiBase = complicationsApi }: { apiBase?: string }) {
  const isDoctor = getRoles().some((role) => role.toUpperCase() === "MEDECIN");
  return (
    <div className="ia-medecin">
      <header className="topbar">
        <div className="topbar-content">
          <div className="header-brand">
            <img className="brand-logo" src={brandLogo} alt="Maroc Smart Health Nation" />
            <div className="brand-copy">
              <span>Plateforme hospitalière nationale · Maroc 2030</span>
            </div>
          </div>
          <button className="quiet-button" aria-label="Se déconnecter" onClick={() => void logout()}>
            <LogOut size={16} /> Se déconnecter
          </button>
        </div>
      </header>
      <main>
        {isDoctor ? (
          <Complications apiBase={apiBase} />
        ) : (
          <p className="notice" role="alert">
            Cet espace est réservé aux médecins. Les chercheurs peuvent ouvrir le modèle depuis leur espace de
            recherche.
          </p>
        )}
      </main>
    </div>
  );
}
