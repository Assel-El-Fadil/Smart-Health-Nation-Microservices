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
  (Membre 6), `mode = REAL`. L’adaptateur d’ordonnance est requis. Le contrôle de fraude
  synchrone est facultatif. Avec Kafka activé, le lot 5 analyse l’événement
  `fse.validee` publié après la liquidation.

Idempotence : clé = `Idempotency-Key` ou `dispensation_id`, avec empreinte SHA-256 du payload.
Création et rejeu répondent 200 (`idempotent` false puis true) ; une même clé avec un payload
différent donne 409 `CONFLIT_IDEMPOTENCE`. Aucun en-tête `Location`.

Erreurs (corps `{ "code", "message" }`) : 400 `VALIDATION_ERROR` (JSON illisible actuellement
remappé vers ce code, bien que `MALFORMED_REQUEST` soit défini), 401 `UNAUTHENTICATED`,
403 `FORBIDDEN`, 404 `INS_INCONNU`, 409 `CONFLIT_IDEMPOTENCE`, 422 `PRESCRIPTION_INVALIDE` /
`DROITS_FERMES` / `CONSENTEMENT_REFUSE` / `FRAUDE_REJETEE`, 502 `INS_SERVICE_INDISPONIBLE`,
504 `INS_SERVICE_TIMEOUT`, 503 `LIQUIDATION_INDISPONIBLE` ou `PHARMACIE_INDISPONIBLE`
(adaptateur d’ordonnance absent), 500 `ERREUR_INTERNE`.

Le socle `/fse/**` est partagé avec le Membre 1 (`/fse/consultation`, authentifié sans
restriction de rôle) et le Membre 6 (liquidation) : les matchers de `SecurityConfig` restent
spécifiques par route.

Construction et exécution locales (depuis `ms-facturation-amo`) :

```powershell
./mvnw.cmd clean verify
docker compose up -d
$env:SPRING_PROFILES_ACTIVE = "dev"; ./mvnw.cmd spring-boot:run
```

---

## Kafka — Outbox & Consommateur 

Documentation complète : [`docs/kafka-outbox.md`](docs/kafka-outbox.md).

### Démarrer Kafka localement (KRaft, sans ZooKeeper)

```powershell
# Depuis ms-facturation-amo/
docker compose up -d

# Interface graphique optionnelle (Kafka UI sur http://localhost:8090)
docker compose --profile kafka-ui up -d
```

### Démarrer le service avec Kafka activé

```powershell
$env:SPRING_PROFILES_ACTIVE = "dev"
$env:FACTURATION_KAFKA_ENABLED = "true"
./mvnw.cmd spring-boot:run
```

> Sans `FACTURATION_KAFKA_ENABLED=true`, le relais est désactivé. En mode réel
> (`APP_STUBS_ENABLED=false`), les événements restent durables en outbox PostgreSQL.
> En profil `dev` ou `test`, les stubs restent disponibles avec `APP_STUBS_ENABLED=true`.

### Commandes de démonstration

**1. Soumettre une FSE pharmacie :**

```powershell
curl -s -X POST http://localhost:8080/api/v1/fse/pharmacy `
  -H "Content-Type: application/json" `
  -H "Authorization: Bearer <JWT>" `
  -H "Idempotency-Key: DISP-DEMO-001" `
  -H "X-Correlation-ID: demo-corr-001" `
  -d '{
    "dispensation_id":   "DISP-DEMO-001",
    "fse_id":            "FSE-DEMO-001",
    "ins":               "INS-DEMO-2026-001",
    "ordonnance_id":     "ORD-2026-99999",
    "date_dispensation": "2026-11-28",
    "code_cip":          "CIP-3400930123456",
    "quantite":          2,
    "montant_facture":   24.50,
    "pharmacie_id":      "PHARMACIE_DEMO_001",
    "organisme":         "CNSS",
    "inpe_pharmacien":   "INPE-PH-00881"
  }' | jq .
```

**2. Observer le topic `fse.validee` (après le relay) :**

```powershell
docker exec ms-facturation-amo-kafka-1 `
  /opt/kafka/bin/kafka-console-consumer.sh `
  --bootstrap-server localhost:9092 `
  --topic fse.validee `
  --from-beginning `
  --property print.key=true
```

**3. Simuler un paiement PAID depuis `ms-paiement` :**

```powershell
# Envoyer sur paiement.ordonne
echo '{"event_id":"b2c3d4e5-f6a7-8901-bcde-f12345678901","type":"paiement.ordonne","version":1,"occurred_at":"2026-11-29T20:00:00Z","fse_id":"FSE-DEMO-001","payment_reference":"PAY-DEMO-001","status":"PAID","montant":24.50,"motif":null}' | `
  docker exec -i ms-facturation-amo-kafka-1 `
    /opt/kafka/bin/kafka-console-producer.sh `
    --bootstrap-server localhost:9092 `
    --topic paiement.ordonne
```

**4. Réémettre le même message (idempotence) :**

```powershell
# Même commande qu'au point 3 — le consumer doit ignorer le doublon.
# Résultat : 1 seule ligne dans payment_trace, statut_fse inchangé.
```

**5. Vérifier l'état en base (psql) :**

```sql
-- Outbox publiée
SELECT aggregate_id, attempts, published_at
  FROM outbox_event WHERE aggregate_id = 'FSE-DEMO-001';

-- Statut FSE mis à jour
SELECT fse_id, statut_fse FROM fse_pharmacy WHERE fse_id = 'FSE-DEMO-001';

-- Trace de paiement (1 seule ligne même après doublon)
SELECT * FROM payment_trace WHERE fse_id = 'FSE-DEMO-001';

-- Outbox en attente (lag)
SELECT count(*) FROM outbox_event WHERE published_at IS NULL;
```

**6. Observer le DLT (messages en erreur) :**

```powershell
docker exec ms-facturation-amo-kafka-1 `
  /opt/kafka/bin/kafka-console-consumer.sh `
  --bootstrap-server localhost:9092 `
  --topic paiement.ordonne.DLT `
  --from-beginning
```

**Script de démo automatisé :**

```bash
# (Linux / WSL / Git Bash)
chmod +x scripts/demo-outbox.sh
./scripts/demo-outbox.sh http://localhost:8080
```

### Reset base locale (si les migrations V10/V11 ont déjà été appliquées manuellement)

```powershell
docker compose down -v
docker compose up -d
# Flyway réapplique V1 + V10 + V11 automatiquement au démarrage.
```
