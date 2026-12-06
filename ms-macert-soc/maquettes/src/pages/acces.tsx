/** Connexion (déléguée à G1), choix de l'établissement actif (écran G1) et refus d'accès. */
import { useState } from "react";
import { COMPTES, type Compte } from "../data";
import { ESPACE_LIBELLE, espacesDuCompte, nomEtablissement } from "../domain";
import { DevNote, Logo } from "../layout";
import { useStore } from "../store";
import type { ErreurAffichee } from "../api";
import { Badge, Button, Card, Icon, Modal, Text } from "../ui";
import { JsonBloc } from "../layout";

export function Connexion() {
  const s = useStore();
  const [etape, setEtape] = useState<"accueil" | "g1" | "chargement" | "etablissement">("accueil");
  const [choisi, setChoisi] = useState<Compte | null>(null);
  const [etab, setEtab] = useState("");

  const continuer = (c: Compte) => {
    setChoisi(c);
    if (c.etablissements.length > 1) {
      setEtab(c.etablissement_actif ?? c.etablissements[0]);
      setEtape("etablissement");
      return;
    }
    setEtape("chargement");
    window.setTimeout(() => s.connecter(c), 700);
  };

  // Mode réel : retour de G1 (échange du code PKCE, lecture de GET /moi) en cours
  if (etape === "chargement" || (s.modeReel && s.chargement))
    return (
      <div className="auth-loading">
        <div className="loader" />
        <Text className="login-title">Retour de Smart Health ID…</Text>
        <Text className="muted">Vérification de la signature du jeton (JWKS G1) et lecture des rôles.</Text>
      </div>
    );

  if (etape === "etablissement" && choisi)
    return (
      <div className="standalone">
        <div className="standalone-top">
          <Badge tone="g1" icon="lock">
            Écran fourni par G1 · Smart Health ID
          </Badge>
        </div>
        <div className="select-place">
          <Text className="eyebrow">SMART HEALTH ID</Text>
          <h1 className="page-title">Choisissez votre établissement actif</h1>
          <Text className="page-subtitle">
            Votre compte est rattaché à plusieurs établissements. G1 place votre choix dans la claim
            « etablissement_actif » du jeton ; S3 ne vous montrera que les incidents de cet établissement.
          </Text>
          <div className="place-list" role="radiogroup" aria-label="Établissement actif">
            {choisi.etablissements.map((id) => (
              <button
                type="button"
                role="radio"
                aria-checked={etab === id}
                key={id}
                className={`place-card ${etab === id ? "selected" : ""}`}
                onClick={() => setEtab(id)}
              >
                <div className="place-icon">
                  <Icon name="building" />
                </div>
                <div>
                  <Text className="place-name">{nomEtablissement(id)}</Text>
                  <Text className="muted">Code G1 : {id}</Text>
                </div>
                {etab === id && (
                  <span className="radio-checked">
                    <Icon name="check" size={14} />
                  </span>
                )}
              </button>
            ))}
          </div>
          <Button full onClick={() => s.connecter(choisi, etab)}>
            Continuer vers maCERT-Santé
          </Button>
        </div>
        <DevNote title="Établissement actif (géré par G1)">
          S3 n’expose aucun endpoint de session. Il lit les claims « etablissements » et
          « etablissement_actif » du jeton et filtre côté serveur toutes les données du RSSI. Changer
          d’établissement = nouveau jeton émis par G1.
        </DevNote>
      </div>
    );

  if (etape === "g1")
    return (
      <div className="standalone">
        <div className="standalone-top">
          <Badge tone="g1" icon="lock">
            Écran fourni par G1 · Smart Health ID (CIN + code OTP)
          </Badge>
        </div>
        <div className="select-place">
          <Text className="eyebrow">MODE DÉMONSTRATION</Text>
          <h1 className="page-title">Choisissez un compte de test</h1>
          <Text className="page-subtitle">
            En production, l’utilisateur saisit sa CIN puis le code OTP reçu. G1 renvoie un jeton
            contenant ses rôles ; S3 en déduit les espaces auxquels il a accès.
          </Text>
          <div className="account-list">
            {COMPTES.map((c) => {
              const ref = s.referents.find((r) => r.uid === c.uid);
              const espaces = espacesDuCompte(c.roles, Boolean(ref));
              return (
                <button type="button" key={c.uid} className="place-card" onClick={() => continuer(c)}>
                  <div className="avatar">
                    {c.nom
                      .split(" ")
                      .map((n) => n[0])
                      .join("")}
                  </div>
                  <div>
                    <Text className="place-name">{c.nom}</Text>
                    <Text className="muted">
                      uid {c.uid} · roles [{c.roles.join(", ")}]
                      {ref ? ` · référent ${ref.service}` : ""}
                    </Text>
                    <div className="chip-row">
                      {espaces.map((e) => (
                        <Badge key={e} tone="neutral">
                          {ESPACE_LIBELLE[e]}
                        </Badge>
                      ))}
                      {!espaces.length && <Badge tone="danger">Aucun accès à S3</Badge>}
                    </div>
                  </div>
                  <Icon name="chevron" />
                </button>
              );
            })}
          </div>
          <Button variant="ghost" onClick={() => setEtape("accueil")}>
            Retour
          </Button>
        </div>
      </div>
    );

  return (
    <div className="access-page">
      <div className="access-brand">
        <Logo />
        <div className="access-illustration">
          <div className="radar" />
          <Icon name="shield" size={72} />
        </div>
        <Text className="access-kicker">MAROC SMART HEALTH NATION · G4 · S3</Text>
        <Text className="access-hero">La cybersécurité au service de la santé.</Text>
        <Text className="access-copy">
          Un centre national pour détecter, qualifier et coordonner la réponse aux incidents de
          sécurité du secteur de la santé. Le CERT recommande ; les services et les hôpitaux appliquent.
        </Text>
      </div>
      <Card className="login-card">
        <Badge tone="safe" icon="shield">
          Service national sécurisé
        </Badge>
        <h1 className="login-title">Bienvenue</h1>
        {s.sessionExpiree && (
          <div className="notice notice-amber compact" role="alert">
            <Icon name="clock" />
            <Text>
              Votre session a expiré (401 UNAUTHENTICATED). Reconnectez-vous : aucune action n’a été enregistrée
              sans jeton valide.
            </Text>
          </div>
        )}
        {s.erreurConnexion && (
          <div className="notice notice-amber compact" role="alert">
            <Icon name="alert" />
            <Text>{s.erreurConnexion}</Text>
          </div>
        )}
        <Text className="login-copy">
          Connectez-vous avec votre identité professionnelle nationale pour accéder à votre espace.
        </Text>
        <Button full icon="lock" onClick={() => (s.modeReel ? s.seConnecterG1() : setEtape("g1"))}>
          Se connecter avec Smart Health ID
        </Button>
        <div className="divider">
          <span />
          Connexion déléguée à G1
          <span />
        </div>
        <div className="login-help">
          <Icon name="lock" />
          <Text>
            maCERT-Santé ne reçoit jamais votre mot de passe ni votre code OTP. L’authentification est
            gérée par Smart Health ID (ms-identite-ins).
          </Text>
        </div>
      </Card>
      <DevNote title="Connexion déléguée (OAuth 2 · code d’autorisation + PKCE)">
        Client public de G1 (VITE_G1_CLIENT_ID, « macert-soc » par défaut), PKCE S256 et sans secret.
        Redirection vers {"{GATEWAY}"}/oauth2/authorize, retour sur /auth/callback avec un code échangé
        contre un jeton RS256 (issuer http://localhost:8001, audience platform-api) et un jeton de
        rafraîchissement à usage unique. S3 vérifie la signature via /oauth2/jwks et lit les claims sub,
        uid, roles, etablissements et etablissement_actif ; GET /moi indique en plus si le compte est
        référent. Aucun endpoint S3 n’est appelé avant d’avoir le jeton.
        {s.modeReel ? " Mode réel actif (VITE_MODE_API=reel)." : " Mode maquette : comptes de démonstration."}
      </DevNote>
    </div>
  );
}

export function Refuse() {
  const s = useStore();
  return (
    <div className="standalone centered">
      <div className="error-code">403</div>
      <div className="denied-icon">
        <Icon name="lock" size={34} />
      </div>
      <h1 className="page-title">Accès refusé</h1>
      <Text className="page-subtitle narrow">
        {s.compte && s.espaces.length
          ? `Votre espace « ${ESPACE_LIBELLE[s.espace]} » ne permet pas d’accéder à cette page. Cette tentative a été tracée.`
          : "Votre compte n’a aucun rôle donnant accès à maCERT-Santé (ANALYSTE_CERT, DECLARANT_HOPITAL, SUPER_ADMIN ou référent enregistré)."}
      </Text>
      <Button variant="secondary" onClick={() => (s.compte && s.espaces.length ? s.changerEspace(s.espace) : s.connecter(null))}>
        {s.compte && s.espaces.length ? "Retour à mon espace" : "Retour à la connexion"}
      </Button>
      <DevNote title="Contrôle d’accès">
        Les autorisations sont vérifiées côté API (rôle + périmètre) ; l’interface ne fait que masquer.
        Réponse standard G1 : {"{status: 403, error, code: \"FORBIDDEN\", message, path, timestamp}"}.
        Un numéro d’incident d’un autre établissement renvoie 404 INCIDENT_INCONNU (pas 403), pour ne
        pas révéler son existence.
      </DevNote>
    </div>
  );
}

/** Corps d'erreur affiché tel que renvoyé par S3 (§8.4), avec l'identifiant de corrélation. */
function CorpsErreur({ e }: { e: ErreurAffichee }) {
  const { titre: _t, conseil: _c, rejouable: _r, correlation_id, ...corps } = e;
  return (
    <>
      <Text className="muted small">
        Référence à communiquer : <code>{correlation_id}</code> (en-tête X-Correlation-ID)
      </Text>
      <JsonBloc titre={`Réponse ${e.status} ${e.code}`} valeur={corps} />
    </>
  );
}

const ICONE_ERREUR = (status: number) => (status === 404 ? "search" : status === 409 || status === 422 ? "alert" : status === 429 ? "clock" : "server");

/** Page en erreur (GET) : remplace le contenu de la page ; la navigation reste disponible. */
export function EtatErreur() {
  const s = useStore();
  const e = s.erreurPage!;
  return (
    <div className="etat-erreur" role="alert">
      <div className="error-code">{e.status}</div>
      <div className={`denied-icon ${e.status >= 500 ? "tone-red" : "tone-amber"}`}>
        <Icon name={ICONE_ERREUR(e.status)} size={34} />
      </div>
      <h1 className="page-title">{e.titre}</h1>
      <Text className="page-subtitle narrow">{e.conseil}</Text>
      <div className="button-row center">
        {e.rejouable && (
          <Button icon="refresh" onClick={s.recharger}>
            Réessayer
          </Button>
        )}
        <Button variant="secondary" onClick={() => s.changerEspace(s.espace)}>
          Retour à l’accueil de mon espace
        </Button>
      </div>
      <div className="etat-erreur-corps">
        <CorpsErreur e={e} />
      </div>
      <DevNote title={`Erreur ${e.status} · ${e.code}`}>
        Le front se base sur « code » (stable), jamais sur « message ». 401 : nouveau jeton G1 puis retour à la
        page. 404 : ne pas distinguer « inexistant » et « autre établissement ». 429 : respecter Retry-After.
        502, 503, 504 et 500 : proposer « Réessayer » ; un POST rejoué garde la même Idempotency-Key.
      </DevNote>
    </div>
  );
}

/** Erreur d'une action (POST, PATCH, DELETE) : affichée par-dessus le formulaire, qui reste rempli. */
export function ErreurAction() {
  const s = useStore();
  const e = s.erreurApi;
  if (!e) return null;
  const fermer = () => s.setErreurApi(null);
  const relire = e.status === 409 || e.status === 422;
  return (
    <Modal titre={`${e.status} · ${e.titre}`} onClose={fermer}>
      <div className={`notice ${e.status >= 500 ? "notice-red" : "notice-amber"}`}>
        <Icon name={ICONE_ERREUR(e.status)} />
        <Text>{e.conseil}</Text>
      </div>
      <CorpsErreur e={e} />
      <div className="modal-actions">
        {relire ? (
          <Button
            icon="refresh"
            onClick={() => {
              fermer();
              void s.actualiser(); // mode réel : GET de la version à jour
              s.toast("Incident relu : version à jour chargée (GET).");
            }}
          >
            Relire l’incident
          </Button>
        ) : (
          <Button onClick={fermer}>{e.rejouable ? "Compris, je réessaierai" : "Fermer"}</Button>
        )}
      </div>
    </Modal>
  );
}
