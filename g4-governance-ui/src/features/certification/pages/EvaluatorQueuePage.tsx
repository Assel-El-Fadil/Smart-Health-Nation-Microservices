import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { ClipboardCheck, RefreshCw, Search } from 'lucide-react';
import { Link, useNavigate } from 'react-router-dom';
import { useAuth } from '../../../shared/auth/AuthContext';
import { StatusBadge } from '../../../shared/layout/StatusBadge';
import { s2Api } from '../api/s2Api';
import type { DossierStatus, DossierSummary, PageResponse, RiskClass } from '../types';
import { describeApiError, formatDateTime } from '../utils/formatters';

const PAGE_SIZE = 10;

const DOSSIER_STATUSES: DossierStatus[] = [
  'SUBMITTED',
  'UNDER_REVIEW',
  'COMPLEMENT_REQUESTED',
  'IN_EVALUATION',
  'EVALUATED',
  'CERTIFIED',
  'REJECTED',
  'WITHDRAWN',
  'EXPIRED',
  'DRAFT',
];

export function EvaluatorQueuePage() {
  const { token, user } = useAuth();
  const navigate = useNavigate();

  const [status, setStatus] = useState<DossierStatus | ''>('SUBMITTED');
  const [riskClass, setRiskClass] = useState<RiskClass | ''>('');
  const [assignedInput, setAssignedInput] = useState('');
  const [appliedAssigned, setAppliedAssigned] = useState('');
  const [page, setPage] = useState(0);

  const [data, setData] = useState<PageResponse<DossierSummary> | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const load = useCallback(async () => {
    if (!token) return;
    setLoading(true);
    setError(null);
    try {
      const res = await s2Api.listStaffDossiers(
        {
          status,
          riskClass,
          assignedTo: appliedAssigned,
          page,
          size: PAGE_SIZE,
        },
        token,
      );
      setData(res);
    } catch (err) {
      setError(describeApiError(err, "Impossible de charger la file d'instruction."));
    } finally {
      setLoading(false);
    }
  }, [token, status, riskClass, appliedAssigned, page]);

  useEffect(() => {
    void load();
  }, [load]);

  function handleFilterSubmit(e: FormEvent) {
    e.preventDefault();
    setPage(0);
    setAppliedAssigned(assignedInput.trim());
  }

  function applyQuickMine() {
    if (!user?.uid) return;
    setPage(0);
    setStatus('');
    setAssignedInput(user.uid);
    setAppliedAssigned(user.uid);
  }

  function handleReset() {
    setStatus('');
    setRiskClass('');
    setAssignedInput('');
    setAppliedAssigned('');
    setPage(0);
  }

  const items = data?.content ?? [];
  const total = data?.totalElements ?? 0;
  const totalPages = Math.max(1, Math.ceil(total / PAGE_SIZE));

  return (
    <div className="stack">
      <div className="page-header">
        <div>
          <h1>File d&apos;instruction (Évaluateur)</h1>
          <p className="page-subtitle">
            Prenez en charge les dossiers soumis, demandez des compléments ou lancez l&apos;évaluation sur jeu scellé.
          </p>
        </div>
        <div style={{ display: 'flex', gap: '0.5rem', flexWrap: 'wrap' }}>
          {user?.uid && (
            <button type="button" className="btn" onClick={applyQuickMine}>
              <ClipboardCheck size={15} />
              Mes dossiers assignés
            </button>
          )}
          <button type="button" className="btn" onClick={() => void load()} disabled={loading}>
            <RefreshCw size={15} />
            Actualiser
          </button>
        </div>
      </div>

      <section className="card">
        <form className="toolbar" onSubmit={handleFilterSubmit}>
          <div className="field">
            <label htmlFor="eval-status">Statut</label>
            <select
              id="eval-status"
              className="select-input"
              value={status}
              onChange={(e) => {
                setPage(0);
                setStatus(e.target.value as DossierStatus | '');
              }}
            >
              <option value="">Tous</option>
              {DOSSIER_STATUSES.map((s) => (
                <option key={s} value={s}>
                  {s}
                </option>
              ))}
            </select>
          </div>

          <div className="field">
            <label htmlFor="eval-risk">Classe de risque</label>
            <select
              id="eval-risk"
              className="select-input"
              value={riskClass}
              onChange={(e) => {
                setPage(0);
                setRiskClass(e.target.value as RiskClass | '');
              }}
            >
              <option value="">Toutes</option>
              <option value="LOW">LOW</option>
              <option value="MEDIUM">MEDIUM</option>
              <option value="HIGH">HIGH</option>
            </select>
          </div>

          <div className="field" style={{ flex: '1 1 220px' }}>
            <label htmlFor="eval-assigned">Évaluateur assigné (UID)</label>
            <input
              id="eval-assigned"
              type="text"
              className="text-input"
              placeholder="Ex. u-eval-01"
              value={assignedInput}
              onChange={(e) => setAssignedInput(e.target.value)}
            />
          </div>

          <button type="submit" className="btn btn-primary">
            <Search size={15} />
            Filtrer
          </button>

          {(status || riskClass || appliedAssigned) && (
            <button type="button" className="btn" onClick={handleReset}>
              Tout afficher
            </button>
          )}
        </form>

        {error && <div className="error-banner">{error}</div>}

        {loading && !data ? (
          <div className="empty-state">Chargement de la file d&apos;instruction...</div>
        ) : items.length === 0 ? (
          <div className="empty-state">Aucun dossier ne correspond aux filtres sélectionnés.</div>
        ) : (
          <>
            <div className="table-wrap">
              <table className="table">
                <thead>
                  <tr>
                    <th>Système IA</th>
                    <th>Type</th>
                    <th>Risque</th>
                    <th>Statut</th>
                    <th>Évaluateur</th>
                    <th>Soumis le</th>
                    <th>Mis à jour</th>
                    <th>Actions</th>
                  </tr>
                </thead>
                <tbody>
                  {items.map((dossier) => (
                    <tr
                      key={dossier.id}
                      className="clickable-row"
                      onClick={() => navigate(`/certification/dossiers/${dossier.id}`)}
                    >
                      <td>
                        <strong>{dossier.aiName}</strong>
                        <div style={{ fontSize: '0.78rem', color: 'var(--text-muted)' }}>
                          <code>{dossier.aiId}</code> · {dossier.organization}
                        </div>
                      </td>
                      <td>
                        <StatusBadge status={dossier.type} />
                      </td>
                      <td>
                        <StatusBadge status={dossier.riskClass} />
                      </td>
                      <td>
                        <StatusBadge status={dossier.status} />
                      </td>
                      <td>{dossier.assignedEvaluatorUid ? <code>{dossier.assignedEvaluatorUid}</code> : '—'}</td>
                      <td>{formatDateTime(dossier.submittedAt)}</td>
                      <td>{formatDateTime(dossier.updatedAt)}</td>
                      <td>
                        <div style={{ display: 'flex', gap: '0.4rem' }} onClick={(e) => e.stopPropagation()}>
                          <Link to={`/certification/dossiers/${dossier.id}`} className="btn btn-sm">
                            Instruire
                          </Link>
                          {(dossier.status === 'IN_EVALUATION' || dossier.status === 'EVALUATED') && (
                            <Link
                              to={`/certification/dossiers/${dossier.id}/evaluation`}
                              className="btn btn-sm btn-primary"
                            >
                              Évaluation
                            </Link>
                          )}
                        </div>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>

            <div className="pagination">
              <span>
                {total} dossier{total > 1 ? 's' : ''} · Page {page + 1} / {totalPages}
              </span>
              <div style={{ display: 'flex', gap: '0.5rem' }}>
                <button
                  type="button"
                  className="btn btn-sm"
                  disabled={page <= 0 || loading}
                  onClick={() => setPage((p) => Math.max(0, p - 1))}
                >
                  Précédent
                </button>
                <button
                  type="button"
                  className="btn btn-sm"
                  disabled={page + 1 >= totalPages || loading}
                  onClick={() => setPage((p) => p + 1)}
                >
                  Suivant
                </button>
              </div>
            </div>
          </>
        )}
      </section>
    </div>
  );
}
