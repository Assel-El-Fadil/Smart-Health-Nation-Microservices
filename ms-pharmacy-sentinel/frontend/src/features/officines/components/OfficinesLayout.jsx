import React from 'react';
import SiteLayout from '../../../shared/layout/SiteLayout';
import Icon from '../../../shared/ui/Icon';
import { clearDevToken, getDevToken } from '../../../shared/auth/session';
import { directory, publicDirectory } from '../paths';

export default function OfficinesLayout({ publicPage, ...props }) {
  const portalUrl = import.meta.env.VITE_PORTAL_URL;
  const navigation = <>
    <a className="nav-link" href={publicPage ? directory : publicDirectory}>{publicPage ? "Administration" : "Annuaire public"}</a>
    {!publicPage && import.meta.env.DEV && getDevToken() && <button className="nav-link link-button" onClick={() => { clearDevToken(); window.location.reload(); }}>Retirer le jeton local</button>}
    {portalUrl && <a className="nav-link" href={portalUrl}>Portail global <Icon name="arrow" /></a>}
  </>;
  return <SiteLayout {...props} navigation={navigation} home={publicPage ? publicDirectory : directory}
    sectionLabel={publicPage ? "Pharmacy Sentinel" : "Administration pharmacie"} />;
}
