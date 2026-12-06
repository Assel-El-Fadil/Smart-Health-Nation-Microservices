import React, { useState } from 'react';
import Button from '../../shared/ui/Button';
import Icon from '../../shared/ui/Icon';
import FormDrawer from '../../shared/ui/FormDrawer';
import PrescriptionBadge from '../../shared/ui/PrescriptionBadge';
import DataTableCard, { SortHeader, useRegistryTable } from '../../shared/ui/DataTableCard';
import { request } from '../../shared/api/request';
import useData from '../../shared/hooks/useData';
import { dateLabel, downloadCsv, matches, movementLabels, statusLabels, stockPath } from './stockDisplay';

const emptyFilters = { query: '', productClass: '', status: '' };
const formatCount = new Intl.NumberFormat('fr-MA');

export default function StockRegister({ office, token }) {
  const [revision, setRevision] = useState(0);
  const [filters, setFilters] = useState(emptyFilters);
  const [drawer, setDrawer] = useState(null);
  const [notice, setNotice] = useState('');
  const path = stockPath(office);
  const data = useData(path + '?revision=' + revision, token);
  const items = data.data || [];
  const rows = items.filter(item => matches(filters.query, item.name, item.code, item.system, item.ingredient)
    && (!filters.productClass || filters.productClass === item.productClass)
    && (!filters.status || filters.status === item.status));
  const table = useRegistryTable(rows, 'name');
  const classes = [...new Set(items.map(item => item.productClass).filter(Boolean))].sort();

  function filter(key, value) {
    setFilters(current => ({ ...current, [key]: value }));
    table.pagination.setPage(1);
  }

  const toolbar = <div className="registry-toolbar">
    <label className="registry-search"><Icon name="search" /><span className="visually-hidden">Rechercher un médicament</span>
      <input type="search" placeholder="Code ou nom du médicament…" value={filters.query} onChange={event => filter('query', event.target.value)} />
    </label>
    <div className="registry-toolbar-actions">
      <label className="registry-filter"><span className="visually-hidden">Classe</span>
        <select value={filters.productClass} onChange={event => filter('productClass', event.target.value)}>
          <option value="">Classe</option>{classes.map(value => <option key={value}>{value}</option>)}
        </select>
      </label>
      <label className="registry-filter"><span className="visually-hidden">Disponibilité</span>
        <select value={filters.status} onChange={event => filter('status', event.target.value)}>
          <option value="">Disponibilité</option>{Object.entries(statusLabels).map(([key, label]) => <option key={key} value={key}>{label}</option>)}
        </select>
      </label>
      <Button onClick={() => { setFilters(emptyFilters); table.pagination.setPage(1); }}>Réinitialiser</Button>
      <Button disabled={!rows.length} onClick={() => downloadCsv('stock.csv',
        ['Système', 'Code', 'Produit', 'Quantité', 'Unité', 'Disponibilité', 'Mise à jour'],
        table.sorted.map(item => [item.system, item.code, item.name, item.quantity, item.unit, statusLabels[item.status], item.updatedAt]))}>
        <Icon name="download" />Exporter CSV
      </Button>
      <Button variant="primary" disabled={!data.data} onClick={() => setDrawer({ kind: 'INITIAL' })}>Ajouter un produit</Button>
    </div>
  </div>;

  return <>
    {data.data && <div className="registry-kpis stock-kpi-filters" role="group" aria-label="Filtrer par disponibilité">
      {['', 'AVAILABLE', 'OUT_OF_STOCK', 'UNKNOWN'].map(status => <button key={status} type="button"
        aria-pressed={filters.status === status} onClick={() => filter('status', status)}>
        <strong>{formatCount.format(status ? items.filter(item => item.status === status).length : items.length)}</strong>
        <span>{statusLabels[status] || 'Toutes les références'}</span>
      </button>)}
    </div>}
    {notice && <p className="stock-save-notice" role="status">{notice}</p>}
    <DataTableCard title="État du stock" note={office.name} toolbar={toolbar} loading={data.loading} error={data.error}
      empty={!rows.length && 'Aucun médicament trouvé.'} pagination={table.pagination}>
      <table className="registry-table registry-table-compact stock-table">
        <thead><tr><th scope="col">Système / Code</th><SortHeader field="name" label="Nom" table={table} />
          <th scope="col">Principe actif</th><th scope="col">Dosage et forme</th>
          <SortHeader field="quantity" label="Quantité" table={table} /><th scope="col">Unité</th>
          <th scope="col">Disponibilité</th><SortHeader field="updatedAt" label="Dernière mise à jour" table={table} />
          <th scope="col">Actions</th>
        </tr></thead>
        <tbody>{table.rows.map(item => <tr key={item.medicationId} className={'stock-row-' + item.status.toLowerCase()}>
          <td><span className="registry-reference-system">{item.system}</span><br /><code>{item.code}</code></td>
          <td><strong>{item.name}</strong>{!item.active && <small>Référence désactivée</small>}</td>
          <td>{item.ingredient}</td><td>{item.strength} · {item.form}</td>
          <td className="stock-number">{item.quantity ?? '—'}</td><td>{item.unit}</td>
          <td><span className={'registry-badge stock-badge-' + item.status.toLowerCase()}><span />{statusLabels[item.status]}</span></td>
          <td>{dateLabel(item.updatedAt)}</td>
          <td><div className="registry-row-actions">
            <StockAction icon="plus" label={item.quantity == null ? 'Initialiser le stock' : 'Réapprovisionner'}
              disabled={!item.active} onClick={() => setDrawer({ kind: item.quantity == null ? 'INITIAL' : 'RESTOCK', item })} />
            <StockAction icon="edit" label="Corriger le stock" disabled={item.quantity == null} onClick={() => setDrawer({ kind: 'CORRECTION', item })} />
            <StockAction icon="menu" label="Voir l’historique du stock" onClick={() => setDrawer({ kind: 'HISTORY', item })} />
          </div></td>
        </tr>)}</tbody>
      </table>
    </DataTableCard>
    <a className="registry-card stock-shortage-link" href="/pharmacien/ruptures">
      <strong>Signaler une rupture</strong><span>Consulter et déclarer les indisponibilités de l’officine.</span><Icon name="next" />
    </a>
    {drawer && <StockDrawer {...drawer} items={items} path={path} token={token} close={() => setDrawer(null)}
      onSaved={message => { setDrawer(null); setNotice(message); setRevision(value => value + 1); }} />}
  </>;
}

function StockAction({ icon, label, ...props }) {
  return <Button className="registry-icon-action" title={label} aria-label={label} {...props}><Icon name={icon} /></Button>;
}

function StockDrawer({ item, kind, items, path, token, close, onSaved }) {
  const [selected, setSelected] = useState(item);
  const [search, setSearch] = useState('');
  const [pending, setPending] = useState(false);
  const [error, setError] = useState('');
  const picking = kind === 'INITIAL' && !item;
  const history = useData(kind === 'HISTORY' ? path + '/' + item.medicationId + '/movements' : null, token);
  const candidates = items.filter(candidate => candidate.active && matches(search, candidate.name, candidate.code, candidate.ingredient));
  const hasActiveProducts = items.some(candidate => candidate.active);

  async function save(event) {
    event.preventDefault();
    if (!selected || pending) return;
    const fields = new FormData(event.currentTarget);
    setPending(true);
    setError('');
    try {
      const movement = await request(path + '/' + selected.medicationId + '/movements', {
        token, method: 'POST', data: { kind, quantity: Number(fields.get('quantity')), reason: fields.get('reason') },
      });
      onSaved(selected.name + ' · Nouveau solde : ' + movement.newQuantity + ' ' + selected.unit + '.');
    } catch (failure) {
      setError(failure.message);
      setPending(false);
    }
  }

  const title = picking ? 'Ajouter un produit' : kind === 'HISTORY' ? 'Historique du stock' : movementLabels[kind];
  return <FormDrawer title={title} description={picking ? 'Sélectionnez une référence active du catalogue des médicaments.' : item?.name}
    context={picking ? 'Catalogue national' : undefined} className={picking ? 'stock-add-drawer' : undefined}
    onClose={close}>
    {kind === 'HISTORY' ? <div className="drawer-body">
      {history.loading && <p role="status">Chargement de l’historique…</p>}
      {history.error && <p className="error" role="alert">{history.error}</p>}
      {history.data?.length === 0 && <p>Aucun mouvement enregistré.</p>}
      {history.data?.length > 0 && <ul className="stock-history">{history.data.map((row, index) => <li key={index}>
        <strong>{movementLabels[row.kind]} · {row.previousQuantity ?? '—'} → {row.newQuantity}</strong>
        <small>{dateLabel(row.occurredAt)} · {row.actorUid}</small>{row.reason && <p>{row.reason}</p>}
      </li>)}</ul>}
    </div> : <form className="drawer-form" onSubmit={save}>
      <div className="drawer-body">
        {picking && <fieldset className="drawer-section stock-catalog-section" disabled={pending}>
          <label className="registry-search stock-catalog-search"><Icon name="search" /><span className="visually-hidden">Rechercher dans le catalogue</span>
            <input type="search" placeholder="Code exact ou nom du médicament…" value={search} onChange={event => setSearch(event.target.value)} />
          </label>
          {candidates.length ? <div className="stock-catalog-results">{candidates.map(candidate => {
            const chosen = selected?.medicationId === candidate.medicationId;
            return <button type="button" key={candidate.medicationId} aria-pressed={chosen}
              disabled={candidate.quantity != null} onClick={() => setSelected(candidate)}>
              <span className="registry-badge positive">{candidate.system}</span>
              <span><strong>{candidate.name} · {candidate.strength}</strong><small>{candidate.ingredient} · {candidate.form} · {candidate.code}</small></span>
              <PrescriptionBadge required={candidate.prescriptionRequired} />
              {candidate.quantity != null ? <small className="stock-already-added">Déjà en stock</small> :
                <span className="stock-catalog-check" aria-hidden="true">{chosen && '✓'}</span>}
            </button>;
          })}</div> : <div className="stock-catalog-empty">
            <strong>{hasActiveProducts ? 'Aucun résultat pour cette recherche' : 'Le catalogue ne contient aucune référence active'}</strong>
            <p>{hasActiveProducts
              ? 'Vérifiez le nom ou le code. Si la fiche est désactivée, demandez à un administrateur de la réactiver.'
              : 'Un administrateur pharmacie doit d’abord créer, importer ou réactiver une fiche médicament.'}</p>
            {hasActiveProducts && search && <Button onClick={() => setSearch('')}>Effacer la recherche</Button>}
          </div>}
          {candidates.length > 0 && candidates.every(candidate => candidate.quantity != null) &&
            <p className="stock-catalog-help">Ces références ont déjà un solde. Utilisez l’action Réapprovisionner dans le tableau des stocks.</p>}
        </fieldset>}
        {selected && <fieldset className="drawer-section stock-initial-section" disabled={pending}>
          <h3>{kind === 'RESTOCK' ? 'Réapprovisionnement' : kind === 'CORRECTION' ? 'Correction d’inventaire' : 'Stock initial'}</h3>
          <div className="stock-picked"><span className="registry-badge positive">{selected.system}</span>
            <div><strong>{selected.name} · {selected.strength}</strong>
              <small>{selected.ingredient} · {selected.form} · {selected.code}</small>
              {selected.quantity != null && <small>Solde actuel : {selected.quantity} {selected.unit}</small>}
            </div>
          </div>
          <label>{kind === 'RESTOCK' ? 'Quantité à ajouter' : kind === 'INITIAL' ? 'Stock initial' : 'Nouveau solde'} *
            <span className="stock-quantity-input"><input name="quantity" type="number" min={kind === 'RESTOCK' ? 1 : 0}
              max={Number.MAX_SAFE_INTEGER} step="1" required /><span>{selected.unit}</span></span>
          </label>
          <label>{kind === 'CORRECTION' ? 'Motif *' : 'Commentaire facultatif'}
            <textarea name="reason" required={kind === 'CORRECTION'} maxLength={500} rows={4}
              placeholder={picking ? 'Précision relative à l’initialisation du stock' : undefined} />
          </label>
        </fieldset>}
        {error && <p className="error" role="alert">{error}</p>}
      </div>
      <div className="drawer-footer"><Button onClick={close}>Annuler</Button>
        <Button type="submit" variant="primary" disabled={!selected || pending}>
          {pending ? 'Enregistrement…' : kind === 'INITIAL' ? 'Ajouter au stock' : 'Enregistrer'}
        </Button>
      </div>
    </form>}
  </FormDrawer>;
}
