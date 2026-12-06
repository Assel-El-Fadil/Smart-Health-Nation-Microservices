import { Link } from 'react-router-dom';
import { StatusBadge } from '../../../shared/layout/StatusBadge';

interface AiGrcPlaceholderProps {
  title: string;
  description: string;
}

export function AiGrcPlaceholderPage({ title, description }: AiGrcPlaceholderProps) {
  return (
    <section className="card">
      <div className="page-header">
        <div>
          <h1>{title}</h1>
          <p className="page-subtitle">Module S1 (`features/ai-grc`, géré indépendamment de S2) — {description}</p>
        </div>
        <StatusBadge status="DRAFT" />
      </div>
      <p style={{ fontSize: '0.9rem', marginBottom: '1rem' }}>
        Lorsque l&apos;équipe S1 (`ms-ai-grc`) livrera ses endpoints, les cartes IA au statut <code>REGISTERED</code>{' '}
        pointeront vers S2 :
      </p>
      <Link to="/certification/dossiers/mine?aiId=ai-7f3a21" className="btn btn-primary" style={{ textDecoration: 'none' }}>
        Ouvrir un dossier S2 pour ai-7f3a21
      </Link>
    </section>
  );
}
