# ms-facturation-amo (Groupe 1)

## Rôle
Gère le cycle de vie de la **Feuille de Soins Électronique (FSE)** selon les règles officielles CNSS / CNOPS :
* Vérification du délai légal de 60 jours et des droits ouverts (via `ms-identite-ins`).
* Codage des actes (**NGAP**, **INPE** praticien) et application du **Tarif National de Référence (TNR)**.
* Calcul automatique de la part AMO (70 % soins courants, 90 % hospitalisation, 100 % ALD) et du reste à charge.
* Transmission de la FSE calculée à `ms-ia-fraude` avant liquidation.

## Endpoints Exposés
* `GET /health` : État du service
* `POST /api/v1/fse/liquidate` : Liquide une FSE et déclenche le contrôle IA (voir `doc/payloads/g1-ms-facturation-amo.json`).

## Statut LOT 2

L'endpoint pharmacie est **implémenté** (tâches 6–9). Contrat JSON : `doc/payloads/g1-ms-facturation-amo-pharmacy.json`.

* `GET /health` : public, renvoie uniquement `{"status":"UP"}` (aucune donnée personnelle).
* `POST /api/v1/fse/pharmacy` : réservé à `PHARMACIEN` / `AGENT_AMO`, JWT Bearer obligatoire.
  En-têtes : `Content-Type: application/json`, `X-Correlation-ID` (optionnel, repris tel quel dans la
  réponse et propagé à `ms-identite-ins`), `Idempotency-Key` (optionnel, sinon `dispensation_id`).

Comportement :

* **STUB** (profils `dev`/`test` **et** `app.stubs.enabled=true`) : `statut_fse = RECUE`,
  `statut_liquidation = EN_ATTENTE_LIQUIDATION`, quatre montants à `null`, `mode = STUB`, aucun
  événement émis. Aucun appel réel à `ms-ia-fraude` : `FraudCheckPort` est un point d'extension.
* **REAL** : `statut_fse = VALIDEE`, `statut_liquidation` et montants fournis par `LiquidationPort`
  (Membre 6), `mode = REAL`. Les montants ne sont calculés que si un port réel est injecté.

Idempotence : clé = `Idempotency-Key` ou `dispensation_id`, avec empreinte SHA-256 du payload.
Création et rejeu répondent 200 (`idempotent` false puis true) ; une même clé avec un payload
différent donne 409 `CONFLIT_IDEMPOTENCE`. Aucun en-tête `Location`.

Erreurs (corps `{ "code", "message" }`) : 400 `VALIDATION_ERROR` (JSON illisible actuellement
remappé vers ce code, bien que `MALFORMED_REQUEST` soit défini), 401 `UNAUTHENTICATED`,
403 `FORBIDDEN`, 404 `INS_INCONNU`, 409 `CONFLIT_IDEMPOTENCE`, 422 `PRESCRIPTION_INVALIDE` /
`DROITS_FERMES` / `CONSENTEMENT_REFUSE` / `FRAUDE_REJETEE`, 502 `INS_SERVICE_INDISPONIBLE`,
504 `INS_SERVICE_TIMEOUT`, 503 `LIQUIDATION_INDISPONIBLE`, 500 `ERREUR_INTERNE`.

Le socle `/fse/**` est partagé avec le Membre 1 (`/fse/consultation`, authentifié sans
restriction de rôle) et le Membre 6 (liquidation) : les matchers de `SecurityConfig` restent
spécifiques par route.

Construction et exécution locales (depuis `ms-facturation-amo`) :

```powershell
./mvnw.cmd clean verify
docker compose up -d
$env:SPRING_PROFILES_ACTIVE = "dev"; ./mvnw.cmd spring-boot:run
```
