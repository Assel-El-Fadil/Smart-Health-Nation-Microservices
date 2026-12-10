import React, { useState } from 'react';
import Button from '../../../shared/ui/Button';
import FormDrawer from '../../../shared/ui/FormDrawer';
import { request } from '../../../shared/api/request';
import { endpoint, directory } from '../paths';
import { officeColumns, parseOfficeCsv } from '../csvImport';

const template = 'data:text/csv;charset=utf-8,' + encodeURIComponent(officeColumns.join(';') + '\r\n');

export default function OfficeImportPage({ token }) {
  const [rows, setRows] = useState(null);
  const [preview, setPreview] = useState(null);
  const [pending, setPending] = useState(false);
  const [error, setError] = useState('');
  const [success, setSuccess] = useState(null);
  const closeHref = directory + window.location.search;
  const invalid = preview?.filter(row => row.errors.length).length ?? 0;

  async function read(event) {
    event.preventDefault();
    const file = new FormData(event.currentTarget).get('csv');
    setRows(null);
    setPreview(null);
    setError('');
    setPending(true);
    try {
      if (!file?.size || file.size > 1_000_000) throw new Error('Choisissez un CSV de 1 Mo maximum.');
      const data = parseOfficeCsv(await file.text());
      setPreview(await request(endpoint + '/imports/preview', { token, method: 'POST', data }));
      setRows(data);
    } catch (failure) {
      setError(failure.message);
    } finally {
      setPending(false);
    }
  }

  async function save() {
    setPending(true);
    setError('');
    try {
      const approved = preview.filter(line => !line.errors.length);
      const result = await request(endpoint + '/imports', {
        token, method: 'POST', data: approved.map(line => rows[line.row - 1]),
      });
      const skipped = [
        ...preview.filter(line => line.errors.length),
        ...result.skipped.map(line => ({ ...line, row: approved[line.row - 1].row })),
      ].sort((left, right) => left.row - right.row);
      setSuccess({ imported: result.imported, skipped });
    } catch (failure) {
      setError(failure.message);
      setPreview(null);
    } finally {
      setPending(false);
    }
  }

  return <FormDrawer title="Importer des officines" closeHref={success ? directory : closeHref}>
    <form className="drawer-form" onSubmit={read}>
      <div className="drawer-body">
        {success ? <section className="drawer-section">
          <p role="status">{success.imported} officine(s) importée(s), {success.skipped.length} ignorée(s).</p>
          <ol className="record-history">{success.skipped.map(({ row, errors }) =>
            <li key={row}><strong>Enregistrement {row}</strong> · {errors.join(' • ')}</li>
          )}</ol>
        </section> : <>
          <section className="drawer-section">
            <h3>Fichier CSV</h3>
            <p>Utilisez les codes du référentiel territorial et une date d’autorisation au format AAAA-MM-JJ. Les deux coordonnées GPS peuvent rester vides.</p>
            <Button href={template} download="modele-officines.csv">Télécharger le modèle</Button>
            <label>Fichier à importer<input type="file" name="csv" accept=".csv,text/csv" required disabled={pending}
              onChange={() => { setPreview(null); setRows(null); setError(''); }} /></label>
            <Button type="submit" disabled={pending}>Prévisualiser</Button>
          </section>
          {preview && <section className="drawer-section">
            <h3>Prévisualisation</h3>
            <p role="status">{preview.length - invalid} ligne(s) valide(s), {invalid} à corriger. Seules les lignes valides seront importées.</p>
            <ol className="record-history">{preview.map(({ row, errors }) => {
              const item = rows[row - 1];
              return <li key={row}><strong>Enregistrement {row}</strong> · {item.office.code || 'Code manquant'} · {item.office.name || 'Nom manquant'}
                {errors.length ? <ul className="error">{errors.map(issue => <li key={issue}>{issue}</li>)}</ul> : <span> · Valide</span>}
              </li>;
            })}</ol>
          </section>}
        </>}
      </div>
      <footer className="drawer-footer">
        {error && <p className="error" role="alert">{error}</p>}
        <Button href={success ? directory : closeHref}>{success ? 'Retour au registre' : 'Annuler'}</Button>
        {!success && <Button variant="primary" disabled={pending || !preview || invalid === preview.length} onClick={save}>Importer les lignes valides</Button>}
      </footer>
    </form>
  </FormDrawer>;
}
