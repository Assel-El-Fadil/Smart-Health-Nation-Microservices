import { useEffect } from 'react';
import { LogOut } from 'lucide-react';
import Complications from '../../../ms-recherche/recherche-ui/src/complications/Complications';
import brandLogo from './assets/smart-health-nation-logo.png';

const tokenKey = 'ia_complications_token';

function getAccessToken() {
  if (!import.meta.env.DEV) return null;
  return sessionStorage.getItem(tokenKey)?.trim().replace(/^Bearer\s+/i, '') || null;
}

// Ce contrôle sert à l'affichage. L'API vérifie la signature, l'expiration et les rôles.
function hasDoctorRole(token: string) {
  try {
    const payload = token.split('.')[1].replace(/-/g, '+').replace(/_/g, '/');
    const { roles } = JSON.parse(atob(payload));
    return Array.isArray(roles) && roles.some(role => typeof role === 'string' && role.toUpperCase() === 'MEDECIN');
  } catch {
    return false;
  }
}

function endTest() {
  sessionStorage.removeItem(tokenKey);
  window.location.reload();
}

export default function App() {
  const token = getAccessToken();
  const isDoctor = token !== null && hasDoctorRole(token);

  useEffect(() => {
    if (isDoctor && location.pathname === '/') {
      history.replaceState(null, '', '/ia-complications');
    }
  }, [isDoctor]);

  if (!import.meta.env.DEV) {
    return <p role="status">La simulation est disponible uniquement en développement local.</p>;
  }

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
          {token && (
            <button className="quiet-button" aria-label="Terminer la simulation" onClick={endTest}>
              <LogOut size={16} /> Terminer la simulation
            </button>
          )}
        </div>
      </header>
      <main>
        {isDoctor ? (
          <Complications apiBase="/api/v1/complications" getAccessToken={getAccessToken} />
        ) : (
          <section className="notice">
            <h1>Simulation IA – Complications</h1>
            {token && <p role="alert">Le jeton fourni est invalide ou ne contient pas le rôle MEDECIN.</p>}
            <p>
              Dans DevTools, ajoutez votre jeton de test INS au stockage de session de cet onglet
              sous la clé <code>{tokenKey}</code>, puis actualisez la page.
            </p>
          </section>
        )}
      </main>
    </div>
  );
}
