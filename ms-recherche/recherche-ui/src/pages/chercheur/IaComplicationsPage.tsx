import { getRoles } from "../../auth/token";
import { complicationsApi } from "../../complications/api";
import Complications from "../../complications/Complications";

export default function IaComplicationsPage() {
  // RequireRole laisse passer toutes les sessions en développement.
  if (import.meta.env.DEV && !getRoles().includes("CHERCHEUR")) {
    return (
      <p role="alert">Connectez-vous avec un compte chercheur pour utiliser le modèle dans cet espace.</p>
    );
  }
  return <Complications apiBase={complicationsApi} />;
}
