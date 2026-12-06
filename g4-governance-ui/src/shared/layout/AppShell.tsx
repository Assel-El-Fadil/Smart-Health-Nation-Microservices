import type { ReactNode } from 'react';
import { NavLink } from 'react-router-dom';
import {
  Activity,
  Award,
  BarChart3,
  ClipboardCheck,
  Database,
  FileText,
  FolderKanban,
  Gavel,
  LogOut,
  ShieldAlert,
  ShieldCheck,
} from 'lucide-react';
import { DEV_PERSONAS, useAuth } from '../auth/AuthContext';
import { ROLES } from '../auth/jwt';

interface NavItem {
  to: string;
  label: string;
  icon: ReactNode;
  roles?: string[];
}

const S2_ITEMS: NavItem[] = [
  { to: '/certification/registry', label: 'Registre public', icon: <Award size={15} /> },
  { to: '/certification/dossiers/mine', label: 'Mes dossiers', icon: <FolderKanban size={15} />, roles: [ROLES.CHERCHEUR] },
  { to: '/certification/review', label: 'File évaluateur', icon: <ClipboardCheck size={15} />, roles: [ROLES.AGENT_AGENCE] },
  { to: '/certification/test-sets', label: 'Jeux scellés', icon: <Database size={15} />, roles: [ROLES.AGENT_AGENCE] },
  {
    to: '/certification/decisions',
    label: 'Décisions comité',
    icon: <Gavel size={15} />,
    roles: [ROLES.MEMBRE_COMITE_CERT],
  },
  {
    to: '/certification/suspensions',
    label: 'Suspensions (M2)',
    icon: <ShieldAlert size={15} />,
    roles: [ROLES.MEMBRE_COMITE_CERT],
  },
  {
    to: '/certification/indicators',
    label: 'Indicateurs',
    icon: <BarChart3 size={15} />,
    roles: [ROLES.AGENT_AGENCE, ROLES.MEMBRE_COMITE_CERT],
  },
];

const S1_ITEMS: NavItem[] = [
  { to: '/ai-grc/my-ais', label: 'Mes IA (S1)', icon: <FileText size={15} />, roles: [ROLES.CHERCHEUR] },
  { to: '/ai-grc/review', label: 'Classification S1', icon: <ShieldCheck size={15} />, roles: [ROLES.AGENT_AGENCE] },
];

export function AppShell({ children }: { children: ReactNode }) {
  const { user, activeDevPersonaId, authError, switching, hasAnyRole, switchDevPersona, logout } = useAuth();

  const visibleS2 = S2_ITEMS.filter((item) => !item.roles || hasAnyRole(...item.roles));
  const visibleS1 = S1_ITEMS.filter((item) => !item.roles || hasAnyRole(...item.roles));

  return (
    <div className="app-root">
      <header className="topbar">
        <div className="topbar-inner">
          <NavLink to="/certification/registry" className="brand">
            <ShieldCheck size={24} />
            <span>
              Maroc Smart Health Nation 2030
              <span className="brand-sub">Portail G4 · AI-GRC (S1) &amp; Certification DM-IA (S2)</span>
            </span>
          </NavLink>

          <div className="auth-controls">
            {user ? (
              <span className="badge badge-info">
                {user.uid} · {user.roles.join(', ') || 'AUCUN_ROLE'}
              </span>
            ) : (
              <span className="badge badge-neutral">Visiteur public</span>
            )}

            {import.meta.env.DEV && (
              <select
                aria-label="Profil de développement"
                className="select-input"
                value={activeDevPersonaId}
                disabled={switching}
                onChange={(e) => void switchDevPersona(e.target.value)}
              >
                {DEV_PERSONAS.map((persona) => (
                  <option key={persona.id} value={persona.id}>
                    {persona.label}
                  </option>
                ))}
                {activeDevPersonaId === 'custom' && <option value="custom">Jeton externe</option>}
              </select>
            )}

            {user && (
              <button type="button" className="btn" onClick={logout} title="Déconnexion">
                <LogOut size={14} />
                Quitter
              </button>
            )}
          </div>
        </div>

        <nav className="nav-bar" aria-label="Navigation principale">
          <div className="nav-inner">
            <div className="nav-group">
              <span className="nav-group-label">S2 · Certification</span>
              {visibleS2.map((item) => (
                <NavLink
                  key={item.to}
                  to={item.to}
                  className={({ isActive }) => (isActive ? 'nav-link active' : 'nav-link')}
                >
                  {item.icon}
                  {item.label}
                </NavLink>
              ))}
            </div>

            {visibleS1.length > 0 && (
              <div className="nav-group">
                <span className="nav-group-label">S1 · AI-GRC</span>
                {visibleS1.map((item) => (
                  <NavLink
                    key={item.to}
                    to={item.to}
                    className={({ isActive }) => (isActive ? 'nav-link active' : 'nav-link')}
                  >
                    {item.icon}
                    {item.label}
                  </NavLink>
                ))}
              </div>
            )}
          </div>
        </nav>
      </header>

      <main className="main-content">
        {authError && <div className="error-banner">{authError}</div>}
        {children}
      </main>

      <footer className="footer">
        <span>
          <Activity size={14} style={{ verticalAlign: 'text-bottom', marginRight: 6 }} />
          Groupe G4 — Gouvernance IA &amp; Certification DM-IA
        </span>
        <span>S1 (`ms-ai-grc`) &amp; S2 (`ms-certification-dm-ia`)</span>
      </footer>
    </div>
  );
}
