import { lazy, Suspense, useEffect } from 'react';

const DoctorPage = lazy(() => import('../../../ms-recherche/recherche-ui/src/complications/MedecinComplicationsPage'));

// Le callback OIDC est déjà enregistré sur recherche-ui (5177).
// Le lien ne transporte ni jeton, ni données du formulaire.
const base = import.meta.env.VITE_RECHERCHE_UI_URL || `${location.protocol}//${location.hostname}:5177`;
const destination = new URL('/medecin/ia-complications', base);
const localTest = import.meta.env.DEV && !!import.meta.env.VITE_DEV_TOKEN;

export default function App() {
  useEffect(() => {
    if (!localTest && destination.origin !== location.origin) {
      location.replace(destination.href);
    }
  }, []);

  if (localTest) {
    return (
      <Suspense fallback={<p role="status">Chargement du modèle…</p>}>
        <DoctorPage apiBase="/api/v1/complications" />
      </Suspense>
    );
  }

  return <a href={destination.href}>Ouvrir le modèle IA dans l’espace médecin</a>;
}
