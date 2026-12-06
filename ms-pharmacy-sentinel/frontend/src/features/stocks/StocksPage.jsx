import React, { useState } from 'react';
import AppHeader from '../../shared/layout/AppHeader';
import PageBanner from '../../shared/layout/PageBanner';
import Button from '../../shared/ui/Button';
import Icon from '../../shared/ui/Icon';
import useData from '../../shared/hooks/useData';
import { getAccessToken, setDevToken } from '../../shared/auth/session';
import StockRegister from './StockRegister';
import StockJournal from './StockJournal';
import ShortagesPage from './ShortagesPage';
import '../../shared/styles/admin.css';
import './stocks.css';

const home = '/pharmacien';
const pages = {
  [home]: ['Tableau de bord', 'Espace pharmacien', 'Accédez aux opérations de votre officine.', 'grid'],
  [home + '/stocks']: ['Stocks', 'Gestion du stock', 'Suivi des quantités disponibles et des mouvements de votre officine.', 'pill'],
  [home + '/mouvements']: ['Mouvements', 'Mouvements de stock', 'Journal chronologique des entrées, sorties et corrections.', 'menu'],
  [home + '/ruptures']: ['Ruptures', 'Signalements de rupture', 'Déclaration et suivi des indisponibilités de votre officine.', 'warning'],
};

export default function StocksPage({ path }) {
  const [token, setToken] = useState(getAccessToken);
  const [dark, setDark] = useState(() => localStorage.getItem('pharmacy-admin-theme') === 'dark');
  const [expanded, setExpanded] = useState(false);
  const [selected, setSelected] = useState(() => sessionStorage.getItem('pharmacist-office') || '');
  const offices = useData(token ? '/me/pharmacies' : null, token);
  const office = offices.data?.find(item => item.code === selected) || offices.data?.[0];
  const [section, title, subtitle] = pages[path];

  function toggleTheme() {
    localStorage.setItem('pharmacy-admin-theme', dark ? 'light' : 'dark');
    setDark(!dark);
  }

  return <div className="admin-shell admin-shell-compact pharmacist-shell" data-theme={dark ? 'dark' : 'light'}>
    <AppHeader dark={dark} toggleTheme={toggleTheme} expanded={expanded} home={home}
      toggleNavigation={() => setExpanded(!expanded)} />
    <div className="admin-shell-body">
      <aside id="pharmacy-admin-navigation" className={'admin-sidebar' + (expanded ? ' expanded' : '')}>
        <div className="admin-sidebar-title"><strong>Sentinelle pharmaceutique</strong><span>Espace pharmacien</span></div>
        <nav aria-label="Navigation pharmacien">
          {[
            ['Pilotage', [home]],
            ['Stock', [home + '/stocks', home + '/mouvements']],
            ['Signalements', [home + '/ruptures']],
          ].map(([group, links]) => <div className="admin-nav-group" key={group}>
            <h2>{group}</h2>
            {links.map(link => <a className="admin-nav-item" href={link} key={link} aria-current={path === link ? 'page' : undefined}>
              <Icon name={pages[link][3]} />{pages[link][0]}
            </a>)}
          </div>)}
        </nav>
      </aside>
      <div className="admin-workspace">
        <PageBanner title={title} subtitle={subtitle} section={section} home={home} />
        <main className="admin-content pharmacist-workspace">
          {import.meta.env.DEV && (!token || offices.error) && <form className="registry-card stock-session"
            onSubmit={event => {
              event.preventDefault();
              const value = new FormData(event.currentTarget).get('accessToken').trim();
              if (value) { setDevToken(value); setToken(value); }
            }}>
            <label>Jeton PHARMACIEN de développement<input name="accessToken" type="password" required /></label>
            <Button type="submit" variant="primary">Ouvrir l’espace</Button>
          </form>}
          {!token && <p>Connectez-vous avec un compte pharmacien.</p>}
          {offices.loading && <p role="status">Chargement des officines…</p>}
          {offices.error && <p className="error" role="alert">{offices.error}</p>}
          {offices.data?.length === 0 && <p className="registry-card feedback">Aucune officine ne vous est affectée.</p>}
          {office && <>
            <div className="registry-card stock-office">
              <label htmlFor={offices.data.length > 1 ? "pharmacist-office" : undefined}><span className="stock-office-icon"><Icon name="shop" /></span>Officine sélectionnée</label>
              {offices.data.length > 1 ? <select id="pharmacist-office" value={office.code} onChange={event => {
                const code = event.target.value;
                sessionStorage.setItem('pharmacist-office', code);
                setSelected(code);
              }}>
                {offices.data.map(item => <option key={item.code} value={item.code}>{item.name} · {item.code}</option>)}
              </select> : <strong className="stock-office-name">{office.name} · {office.code}</strong>}
              <small>{offices.data.length} {offices.data.length === 1 ? 'officine accessible' : 'officines accessibles'}. La sélection s’applique à toutes vos opérations.</small>
            </div>
            {path === home ? <div className="pharmacist-links">
              {Object.entries(pages).slice(1).map(([link, [label, , description, icon]]) =>
                <a className="registry-card" key={link} href={link}><Icon name={icon} /><strong>{label}</strong><small>{description}</small></a>)}
            </div> : path.endsWith('/mouvements') ? <StockJournal key={office.code} office={office} token={token} />
              : path.endsWith('/ruptures') ? <ShortagesPage key={office.code} office={office} token={token} />
              : <StockRegister key={office.code} office={office} token={token} />}
          </>}
        </main>
      </div>
    </div>
  </div>;
}

export function isPharmacistPage(path) {
  return Object.hasOwn(pages, path);
}
