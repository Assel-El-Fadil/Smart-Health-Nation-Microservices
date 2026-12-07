import React, { useState } from 'react';
import AdminLayout from '../../../shared/layout/PharmacyAdminLayout';
import useData from '../../../shared/hooks/useData';
import Button from '../../../shared/ui/Button';
import DataFeedback from '../../../shared/ui/DataFeedback';
import Icon from '../../../shared/ui/Icon';
import '../collecte.css';

const number = new Intl.NumberFormat('fr-MA');
const units = { nombre: '', '%': '%', boites: 'boîtes' };

// Built from the `elements` list of the stats contract: a new indicator needs no front change.
export default function StatisticsPage({ token }) {
  const [revision, setRevision] = useState(0);
  const stats = useData(`/stats?r=${revision}`, token);
  const elements = stats.data?.elements || [];
  const kpis = elements.filter(element => element.affichage === 'kpi');
  const others = elements.filter(element => element.affichage !== 'kpi');

  return <AdminLayout compact title="Statistiques et KPI"
    subtitle="Indicateurs du réseau pharmaceutique publiés pour la plateforme (contrat pharmacy-stats-v2)."
    action={<Button onClick={() => setRevision(value => value + 1)}><Icon name="restore" />Actualiser</Button>}>
    <DataFeedback state={stats} />
    {stats.data && <>
      <section className="safety-source-note"><strong>Source :</strong> {stats.data.source}
        <span> · Généré le {new Date(stats.data.genere_le).toLocaleString('fr-MA')}</span></section>
      <div className="stats-kpis">{kpis.map(element => <Kpi key={element.code} element={element} />)}</div>
      <div className="stats-grid">{others.map(element => <section className="registry-card stats-card" key={element.code}>
        <header><h2>{element.libelle}</h2><Period data={element.donnees} /></header>
        {element.affichage === 'barres' ? <Bars data={element.donnees} />
          : element.affichage === 'courbe' ? <Curve data={element.donnees} />
          : <Table data={element.donnees} />}
      </section>)}</div>
    </>}
  </AdminLayout>;
}

function Period({ data }) {
  const value = data.periode || data.date;
  return value ? <small>{data.periode ? 'Période' : 'Jour'} {value}</small> : null;
}

function Kpi({ element }) {
  const { valeur, unite, numerateur, denominateur } = element.donnees;
  return <div className="registry-card stats-kpi">
    <span>{element.libelle}</span>
    <strong>{number.format(valeur)}{unite === '%' ? ' %' : ''}</strong>
    <small>{denominateur !== undefined ? `${number.format(numerateur)} / ${number.format(denominateur)}`
      : element.donnees.periode ? `Depuis le début de ${element.donnees.periode}` : ' '}</small>
  </div>;
}

function Bars({ data }) {
  const max = Math.max(1, ...data.valeurs);
  const rows = data.categories.map((label, index) => [label, data.valeurs[index]]);
  if (!rows.some(([, value]) => value > 0)) return <p className="feedback">Aucune donnée pour cette période.</p>;
  return <ul className="stats-bars">{rows.map(([label, value]) => <li key={label} className={value ? undefined : 'empty'}>
    <span>{label}</span>
    <div><i style={{ width: `${(100 * value) / max}%` }} /></div>
    <b>{number.format(value)}{data.unite ? ` ${units[data.unite] ?? data.unite}` : ''}</b>
  </li>)}</ul>;
}

function Curve({ data }) {
  const points = data.points || [];
  if (!points.length) return <p className="feedback">Aucune donnée.</p>;
  const width = 480, height = 160, pad = 28;
  const max = Math.max(1, ...points.map(point => point.valeur));
  const x = index => pad + (index * (width - 2 * pad)) / Math.max(1, points.length - 1);
  const y = value => height - pad - (value * (height - 2 * pad)) / max;
  const line = points.map((point, index) => `${x(index)},${y(point.valeur)}`).join(' ');
  return <svg className="stats-curve" viewBox={`0 0 ${width} ${height}`} role="img"
    aria-label={points.map(point => `${point.date} : ${point.valeur}`).join(', ')}>
    <line x1={pad} x2={width - pad} y1={height - pad} y2={height - pad} />
    <polyline points={line} />
    {points.map((point, index) => <g key={point.date}>
      <circle cx={x(index)} cy={y(point.valeur)} r="3.5" />
      <text x={x(index)} y={y(point.valeur) - 8} textAnchor="middle">{number.format(point.valeur)}</text>
      <text x={x(index)} y={height - 8} textAnchor="middle" className="axis">{point.date}</text>
    </g>)}
  </svg>;
}

function Table({ data }) {
  if (!data.lignes?.length) return <p className="feedback">Aucune donnée.</p>;
  return <table className="registry-table registry-table-compact">
    <thead><tr>{data.colonnes.map(column => <th key={column}>{column}</th>)}</tr></thead>
    <tbody>{data.lignes.map((row, index) => <tr key={index}>
      {row.map((cell, cellIndex) => <td key={cellIndex}>{typeof cell === 'number' ? number.format(cell) : cell}</td>)}
    </tr>)}</tbody>
  </table>;
}
