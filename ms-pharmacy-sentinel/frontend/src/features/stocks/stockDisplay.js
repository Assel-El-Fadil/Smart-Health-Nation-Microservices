export const statusLabels = { UNKNOWN: 'Stock inconnu', AVAILABLE: 'Disponible', OUT_OF_STOCK: 'Stock à zéro' };
export const movementLabels = { INITIAL: 'Stock initial', RESTOCK: 'Réapprovisionnement', CORRECTION: 'Correction', DISPENSATION: 'Dispensation' };
export const stockPath = office => '/pharmacist/offices/' + encodeURIComponent(office.code) + '/stocks';
export const dateLabel = value => value ? new Date(value).toLocaleString('fr-MA') : '—';
export function matches(query, ...values) {
  const term = query.trim().toLocaleLowerCase('fr');
  return !term || values.some(value => String(value ?? '').toLocaleLowerCase('fr').includes(term));
}

export function downloadCsv(filename, header, rows) {
  const csv = [header, ...rows].map(row => row.map(value => {
    const input = String(value ?? '');
    const cell = typeof value === 'string' && /^[\s\uFEFF]*[=+@-]|^[\t\r\n]/u.test(input) ? "'" + input : input;
    return '"' + cell.replaceAll('"', '""') + '"';
  }).join(';')).join('\r\n');
  const url = URL.createObjectURL(new Blob(['\uFEFF', csv], { type: 'text/csv;charset=utf-8' }));
  const link = document.createElement('a');
  link.href = url;
  link.download = filename;
  link.click();
  setTimeout(() => URL.revokeObjectURL(url), 1000);
}
