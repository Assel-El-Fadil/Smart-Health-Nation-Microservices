import React, { useState } from 'react';
import Button from '../../shared/ui/Button';
import Icon from '../../shared/ui/Icon';
import DataTableCard, { useRegistryTable } from '../../shared/ui/DataTableCard';
import useData from '../../shared/hooks/useData';
import { dateLabel, downloadCsv, matches, movementLabels, stockPath } from './stockDisplay';

const initialFilters = { query: '', kind: '', from: '', to: '' };
const reference = row => row.dispensationId || String(row.id);

export default function StockJournal({ office, token }) {
  const journal = useData(stockPath(office) + '/movements', token);
  const [filters, setFilters] = useState(initialFilters);
  const rows = (journal.data || []).filter(row => {
    const time = new Date(row.occurredAt);
    return matches(filters.query, row.name, row.code, reference(row))
      && (!filters.kind || row.kind === filters.kind)
      && (!filters.from || time >= new Date(filters.from + 'T00:00:00'))
      && (!filters.to || time <= new Date(filters.to + 'T23:59:59.999'));
  });
  const table = useRegistryTable(rows);
  function update(key, value) {
    setFilters(current => ({ ...current, [key]: value }));
    table.pagination.setPage(1);
  }

  const toolbar = <div className="registry-toolbar">
    <label className="registry-search"><Icon name="search" /><span className="visually-hidden">Produit ou référence</span>
      <input type="search" placeholder="Produit ou référence…" value={filters.query} onChange={event => update('query', event.target.value)} />
    </label>
    <div className="registry-toolbar-actions">
      <label className="registry-filter"><span className="visually-hidden">Type de mouvement</span>
        <select value={filters.kind} onChange={event => update('kind', event.target.value)}>
          <option value="">Type de mouvement</option>
          {Object.entries(movementLabels).map(([key, label]) => <option key={key} value={key}>{label}</option>)}
        </select>
      </label>
      {[['from', 'Date de début'], ['to', 'Date de fin']].map(([key, label]) => <label className="stock-date" key={key}>
        <span className="visually-hidden">{label}</span>
        <input type="date" value={filters[key]} onChange={event => update(key, event.target.value)} />
      </label>)}
      <Button onClick={() => { setFilters(initialFilters); table.pagination.setPage(1); }}>Réinitialiser</Button>
      <Button disabled={!rows.length} onClick={() => downloadCsv('mouvements.csv',
        ['Date', 'Type', 'Produit', 'Variation', 'Solde après', 'Unité', 'Motif', 'Auteur', 'Référence'],
        rows.map(row => [row.occurredAt, movementLabels[row.kind], row.name, row.variation, row.newQuantity, row.unit, row.reason, row.actorUid, reference(row)]))}>
        <Icon name="download" />Exporter CSV
      </Button>
    </div>
  </div>;

  return <DataTableCard title="Entrées, sorties et corrections" note={office.name} toolbar={toolbar} loading={journal.loading}
    error={journal.error} empty={!rows.length && 'Aucun mouvement ne correspond à cette recherche.'} pagination={table.pagination}>
    <table className="registry-table registry-table-compact stock-table">
      <thead><tr>{['Date et heure', 'Type', 'Produit', 'Variation', 'Solde après', 'Motif', 'Auteur', 'Référence'].map(label =>
        <th scope="col" key={label}>{label}</th>)}</tr></thead>
      <tbody>{table.rows.map(row => <tr key={row.id}>
        <td>{dateLabel(row.occurredAt)}</td><td><span className={'registry-badge ' + (row.kind === 'CORRECTION' ? 'stock-correction' : 'positive')}><span />{movementLabels[row.kind]}</span></td>
        <td><strong>{row.name}</strong><small>{row.code}</small></td>
        <td className={row.variation < 0 ? 'stock-negative' : 'stock-positive'}>{row.variation > 0 ? '+' : ''}{row.variation}</td>
        <td>{row.newQuantity} {row.unit}</td><td>{row.reason || '—'}</td><td>{row.actorUid}</td><td><code>{reference(row)}</code></td>
      </tr>)}</tbody>
    </table>
  </DataTableCard>;
}
