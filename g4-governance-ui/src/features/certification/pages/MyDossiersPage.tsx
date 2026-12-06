import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { FolderPlus, RefreshCw } from 'lucide-react';
import { Link, useNavigate, useSearchParams } from 'react-router-dom';
import { useAuth } from '../../../shared/auth/AuthContext';
import { StatusBadge } from '../../../shared/layout/StatusBadge';
import { s2Api } from '../api/s2Api';
import type { DossierSummary, PageResponse } from '../types';
import { describeApiError, formatDateTime } from '../utils/formatters';

const PAGE_SIZE = 10;

export function MyDossiersPage() {
  const { token } = useAuth();
  const navigate = useNavigate();
  const [searchParams] = useSearchParams();

  const [aiId, setAiId] = useState(() => searchParams.get('aiId') ?? '');
  const [opening, setOpening] = useState(false);
  const [openError, setOpenError] = useState<string | null>(null);

  const [page, setPage] = useState(0);
  const [data, setData] = useState<PageResponse<DossierSummary> | null>(null);
  const [loading, setLoading] = useState(true);
  const [listError, setListError] = useState<string | null>(null);

  useEffect(() => {
    const paramAiId = searchParams.get('aiId');
    if (paramAiId) {
      setAiId(paramAiId);
    }
  }, [searchParams]);

  const load = useCallback(async () => {
    if (!token) return;
    setLoading(true);
    setListError(null);
    try {
      const res = await s2Api.listMyDossiers(token, page, PAGE_SIZE);
      setData(res);
    } catch (err) {
      setListError(describeApiError(err, 'Impossible de charger vos dossiers.'));
    } finally {
      setLoading(false);
    }
  }, [token, page]);

  useEffect(() => {
    void load();
  }, [load]);

  async function handleOpenDossier(e: FormEvent) {
    e.preventDefault();
    if (!token || !aiId.trim()) return;
    setOpening(true);
    setOpenError(null);
    try {
      const created = await s2Api.openDossier(aiId, token);
      navigate(`/certification/dossiers/${created.id}`);
    } catch (err) {
      setOpenError(describeApiError(err, "Impossible d'ouvrir le dossier de certification."));
    } finally {
      setOpening(false);
    }
  }

  const items = data?.content ?? [];
  const total = data?.totalElements ?? 0;
  const totalPages = Math.max(1, Math.ceil(total / PAGE_SIZE));

  return (
    <div className="stack">
      <div className="page-header">
        <div>
          <h1>Mes dossiers de certification</h1>
          <p className="page-subtitle">
            Ouvrez un nouveau dossier à partir d&apos;une IA enregistrée dans S1 ou reprenez vos demandes en cours.
          </p>
        </div>
        <button type="button" className="btn" onClick={() => void load()} disabled={loading}>
          <RefreshCw size={15} />
          Actualiser
        </button>
      </div>

      <section className="card">
        <h2 style={{ fontSize: '1.05rem', marginBottom: '0.65rem' }}>Ouvrir un nouveau dossier</h2>
        <form className="toolbar" style={{ marginBottom: openError ? '0.75rem' : 0 }} onSubmit={handleOpenDossier}>
          <div className="field" style={{ flex: '1 1 280px' }}>
            <label htmlFor="open-ai-id">Identifiant IA (S1)</label>
            <input
              id="open-ai-id"
              type="text"
              className="text-input"
              placeholder="Ex. ai-7f3a21"
              value={aiId}
              onChange={(e) => setAiId(e.target.value)}
              required
            />
          </div>
          <button type="submit" className="btn btn-primary" disabled={opening || !aiId.trim()}>
            <FolderPlus size={15} />
            {opening ? 'Ouverture...' : 'Ouvrir le dossier'}
          </button>
        </form>
        {openError && <div className="error-banner" style={{ marginBottom: 0 }}>{openError}</div>}
      </section>

      <section className="card">
        <h2 style={{ fontSize: '1.05rem', marginBottom: '0.75rem' }}>Historique de mes dossiers</h2>

        {listError && <div className="error-banner">{listError}</div>}

        {loading && !data ? (
          <div className="empty-state">Chargement de vos dossiers...</div>
        ) : items.length === 0 ? (
          <div className="empty-state">Vous n&apos;avez encore aucun dossier de certification.</div>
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
                    <th>Ouvert le</th>
                    <th>Soumis le</th>
                    <th>Mis à jour</th>
                    <th></th>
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
                      <td>{formatDateTime(dossier.openedAt)}</td>
                      <td>{formatDateTime(dossier.submittedAt)}</td>
                      <td>{formatDateTime(dossier.updatedAt)}</td>
                      <td>
                        <Link
                          to={`/certification/dossiers/${dossier.id}`}
                          className="btn btn-sm"
                          onClick={(e) => e.stopPropagation()}
                        >
                          Ouvrir
                        </Link>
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
