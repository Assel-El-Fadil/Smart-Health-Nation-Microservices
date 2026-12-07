/// <reference types="vite/client" />

interface ImportMetaEnv {
  /** URL du portail G1 (espace Inspecteur AMO). Dev : port 5173. */
  readonly VITE_G1_PORTAL_URL?: string;
  /** URL de recherche-ui (espaces Chercheur et Comité). Dev : port 5175. */
  readonly VITE_RECHERCHE_UI_URL?: string;
}

interface ImportMeta {
  readonly env: ImportMetaEnv;
}
