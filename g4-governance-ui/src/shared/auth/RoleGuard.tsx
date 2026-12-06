import type { ReactNode } from 'react';
import { ShieldAlert } from 'lucide-react';
import { useAuth } from './AuthContext';

interface RoleGuardProps {
  roles: string[];
  children: ReactNode;
}

export function RoleGuard({ roles, children }: RoleGuardProps) {
  const { user, hasAnyRole } = useAuth();

  if (!user) {
    return (
      <div className="card">
        <div className="page-header">
          <div>
            <h2>Authentification requise</h2>
            <p className="page-subtitle">
              Connectez-vous (ou sélectionnez un profil dev en haut à droite) avec l&apos;un des rôles :{' '}
              <code>{roles.join(', ')}</code>.
            </p>
          </div>
          <ShieldAlert size={24} color="#9a6700" />
        </div>
      </div>
    );
  }

  if (!hasAnyRole(...roles)) {
    return (
      <div className="card">
        <div className="page-header">
          <div>
            <h2>Accès refusé (403)</h2>
            <p className="page-subtitle">
              Votre compte <code>{user.uid}</code> possède les rôles{' '}
              <code>{user.roles.length ? user.roles.join(', ') : 'aucun'}</code>. Rôle requis :{' '}
              <code>{roles.join(' ou ')}</code>.
            </p>
          </div>
          <ShieldAlert size={24} color="#c0392b" />
        </div>
      </div>
    );
  }

  return <>{children}</>;
}
