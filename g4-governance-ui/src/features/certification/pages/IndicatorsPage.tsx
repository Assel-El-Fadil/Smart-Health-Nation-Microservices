import { useCallback, useEffect, useMemo, useState } from 'react';
import { Activity, Award, BarChart3, Clock, RefreshCw, ShieldAlert } from 'lucide-react';
import { useAuth } from '../../../shared/auth/AuthContext';
import { StatusBadge } from '../../../shared/layout/StatusBadge';
import { s2Api } from '../api/s2Api';
import type { IndicatorsResponse } from '../types';
import { describeApiError, formatDateTime } from '../utils/formatters';

function formatDays(value: number | null | undefined): string {
  if (value === null || value === undefined) return '—';
  return `${value} j`;
}

export function IndicatorsPage() {
  const { token } = useAuth();

  const [data, setData] = useState<IndicatorsResponse | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const load = useCallback(async () => {
    if (!token) return;
    setLoading(true);
    setError(null);
    try {
      const res = await s2Api.getIndicators(token);
      setData(res);
    } catch (err) {
      setError(describeApiError(err, 'Impossible de charger les indicateurs S2.'));
    } finally {
      setLoading(false);
    }
  }, [token]);

  useEffect(() => {
    void load();
  }, [load]);

  const statusEntries = useMemo(() => {
    if (!data) return [];
    return Object.entries(data.dossiersByStatus);
  }, [data]);

  const maxStatusCount = useMemo(
    () => Math.max(1, ...statusEntries.map(([, count]) => count)),
    [statusEntries],
  );

  return (
    <div className="stack">
      <div className="page-header">
        <div>
          <h1>Indicateurs de certification</h1>
          <p className="page-subtitle">
            Tableau de bord interne (spécification 11.1) — agrégats sans données individuelles.
          </p>
        </div>
        <button type="button" className="btn" onClick={() => void load()} disabled={loading}>
          <RefreshCw size={15} />
          Actualiser
        </button>
      </div>

      {error && <div className="error-banner">{error}</div>}

      {loading && !data ? (
        <div className="card">
          <div className="empty-state">Chargement des indicateurs...</div>
        </div>
      ) : data ? (
        <>
          <div className="grid-3">
            <section className="card stack" style={{ gap: '0.35rem' }}>
              <div style={{ display: 'flex', alignItems: 'center', gap: '0.45rem', color: 'var(--teal-mid)' }}>
                <Award size={16} />
                <span className="kv-label">IA médicales certifiées</span>
              </div>
              <div style={{ fontSize: '1.85rem', fontWeight: 800, color: 'var(--teal)' }}>
                {data.certifiedCount}
              </div>
              <div style={{ fontSize: '0.82rem', color: 'var(--text-muted)' }}>
                Dont secteur public : <strong>{data.publicSectorCertifiedCount}</strong>
              </div>
            </section>

            <section className="card stack" style={{ gap: '0.35rem' }}>
              <div style={{ display: 'flex', alignItems: 'center', gap: '0.45rem', color: 'var(--warning)' }}>
                <ShieldAlert size={16} />
                <span className="kv-label">IA médicales suspendues</span>
              </div>
              <div style={{ fontSize: '1.85rem', fontWeight: 800, color: 'var(--warning)' }}>
                {data.suspendedCount}
              </div>
              <div style={{ fontSize: '0.82rem', color: 'var(--text-muted)' }}>
                Cas M2 ouverts : <strong>{data.suspensionCases.open}</strong>
              </div>
            </section>

            <section className="card stack" style={{ gap: '0.35rem' }}>
              <div style={{ display: 'flex', alignItems: 'center', gap: '0.45rem', color: 'var(--info)' }}>
                <Clock size={16} />
                <span className="kv-label">Délai moyen d&apos;instruction</span>
              </div>
              <div style={{ fontSize: '1.85rem', fontWeight: 800, color: 'var(--navy)' }}>
                {formatDays(data.averageProcessingDays)}
              </div>
              <div style={{ fontSize: '0.82rem', color: 'var(--text-muted)' }}>
                Hors compléments : <strong>{formatDays(data.averageProcessingDaysExcludingComplements)}</strong> ·{' '}
                {data.decidedDossiers} dossier(s)
              </div>
            </section>
          </div>

          <section className="card stack">
            <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', flexWrap: 'wrap', gap: '0.5rem' }}>
              <div style={{ display: 'flex', alignItems: 'center', gap: '0.45rem' }}>
                <BarChart3 size={18} color="var(--teal)" />
                <h2 style={{ fontSize: '1.05rem' }}>Répartition des dossiers par statut</h2>
              </div>
              <span style={{ fontSize: '0.8rem', color: 'var(--text-muted)' }}>
                Mise à jour : {formatDateTime(data.asOf)}
              </span>
            </div>

            <div className="stack" style={{ gap: '0.55rem' }}>
              {statusEntries.map(([status, count]) => {
                const widthPct = count === 0 ? 0 : Math.max(4, Math.round((count / maxStatusCount) * 100));
                return (
                  <div
                    key={status}
                    style={{
                      display: 'grid',
                      gridTemplateColumns: '190px 1fr 48px',
                      alignItems: 'center',
                      gap: '0.75rem',
                    }}
                  >
                    <div>
                      <StatusBadge status={status} />
                    </div>
                    <div
                      style={{
                        height: 12,
                        borderRadius: 999,
                        background: 'var(--mint-soft)',
                        border: '1px solid var(--border)',
                        overflow: 'hidden',
                      }}
                    >
                      <div
                        style={{
                          width: `${widthPct}%`,
                          height: '100%',
                          background: 'var(--teal-mid)',
                          borderRadius: 999,
                        }}
                      />
                    </div>
                    <strong style={{ textAlign: 'right', fontSize: '0.88rem' }}>{count}</strong>
                  </div>
                );
              })}
            </div>
          </section>

          <div className="grid-2">
            <section className="card stack">
              <div style={{ display: 'flex', alignItems: 'center', gap: '0.45rem' }}>
                <ShieldAlert size={17} color="var(--teal)" />
                <h2 style={{ fontSize: '1rem' }}>Suivi M2 / Objectif 30 jours</h2>
              </div>
              <div className="kv-list">
                <div>
                  <div className="kv-label">Cas ouverts</div>
                  <div className="kv-value">{data.suspensionCases.open}</div>
                </div>
                <div>
                  <div className="kv-label">Cas résolus</div>
                  <div className="kv-value">{data.suspensionCases.resolved}</div>
                </div>
                <div>
                  <div className="kv-label">Résolus sous 30 jours</div>
                  <div className="kv-value">{data.suspensionCases.resolvedWithin30Days}</div>
                </div>
                <div>
                  <div className="kv-label">Délai moyen M2</div>
                  <div className="kv-value">{formatDays(data.suspensionCases.averageReviewDays)}</div>
                </div>
              </div>
            </section>

            <section className="card stack">
              <div style={{ display: 'flex', alignItems: 'center', gap: '0.45rem' }}>
                <Activity size={17} color="var(--teal)" />
                <h2 style={{ fontSize: '1rem' }}>Exécutions &amp; Outbox S3</h2>
              </div>
              <div className="kv-list">
                <div>
                  <div className="kv-label">Évaluations en cours</div>
                  <div className="kv-value">{data.evaluations.running}</div>
                </div>
                <div>
                  <div className="kv-label">Évaluations en échec</div>
                  <div className="kv-value">{data.evaluations.failed}</div>
                </div>
                <div>
                  <div className="kv-label">Outbox S3 en attente</div>
                  <div className="kv-value">{data.s3Deliveries.pending}</div>
                </div>
                <div>
                  <div className="kv-label">Outbox S3 en échec</div>
                  <div className="kv-value">{data.s3Deliveries.failed}</div>
                </div>
              </div>
            </section>
          </div>
        </>
      ) : null}
    </div>
  );
}
