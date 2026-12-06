interface StatusBadgeProps {
  status: string;
}

const GREEN = new Set(['CERTIFIED', 'MAINTAINED', 'FINALIZED', 'COMPLETED', 'REGISTERED', 'ACQUITTE']);
const ORANGE = new Set(['SUSPENDED', 'COMPLEMENT_REQUESTED', 'CONFIRMED', 'MEDIUM', 'EN_ATTENTE', 'PRE_CLASSIFIED']);
const RED = new Set(['REJECTED', 'EXPIRED', 'WITHDRAWN', 'FAILED', 'HIGH', 'ECHEC', 'ABANDONED']);
const BLUE = new Set([
  'DRAFT',
  'SUBMITTED',
  'UNDER_REVIEW',
  'IN_EVALUATION',
  'EVALUATED',
  'PLANNED',
  'RUNNING',
  'OPEN',
  'LOW',
  'INITIAL',
  'RECERTIFICATION',
]);

export function StatusBadge({ status }: StatusBadgeProps) {
  const normalized = status.toUpperCase();
  const variant = GREEN.has(normalized)
    ? 'badge-success'
    : ORANGE.has(normalized)
      ? 'badge-warning'
      : RED.has(normalized)
        ? 'badge-danger'
        : BLUE.has(normalized)
          ? 'badge-info'
          : 'badge-neutral';

  return <span className={`badge ${variant}`}>{status}</span>;
}
