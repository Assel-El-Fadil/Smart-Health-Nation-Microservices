import { getRoles, getToken } from "../../auth/token";
import { clearSession, getValidAccessToken } from "../../auth/oidc";
import Complications from "../../complications/Complications";

const gateway =
  import.meta.env.VITE_API_BASE_URL ||
  (import.meta.env.DEV
    ? ""
    : import.meta.env.VITE_GATEWAY_URL || `${location.protocol}//${location.hostname}:8080`);
const complicationsApi = `${gateway.replace(/\/+$/, "")}/api/v1/complications`;

async function getAccessToken() {
  return (await getValidAccessToken()) ??
    (import.meta.env.DEV && import.meta.env.VITE_DEV_TOKEN ? getToken() : null);
}

function reconnect() {
  clearSession();
  window.location.reload();
}

export default function IaComplicationsPage() {
  // RequireRole laisse passer toutes les sessions en développement.
  if (import.meta.env.DEV && !getRoles().includes("CHERCHEUR")) {
    return (
      <p role="alert">Connectez-vous avec un compte chercheur pour utiliser le modèle dans cet espace.</p>
    );
  }
  return <Complications apiBase={complicationsApi} getAccessToken={getAccessToken} reconnect={reconnect} />;
}
