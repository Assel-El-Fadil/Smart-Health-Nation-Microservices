# Kafka Outbox — `ms-facturation-amo` (Groupe 1)

> Documentation technique pour le rapport final 
>
> Contrats JSON complets : [`doc/payloads/g1-fse-validee-event.json`](../../../doc/payloads/g1-fse-validee-event.json)
> et [`doc/payloads/g1-paiement-ordonne-event.json`](../../../doc/payloads/g1-paiement-ordonne-event.json)
> (à la racine du dépôt, aux côtés des autres fichiers `g1-*.json`).

---

## 1. Problème et solution

### Problème : double-écriture base ↔ broker

Lors de la validation d'une FSE pharmacie, deux effets doivent se produire
**atomiquement** :

1. Mise à jour de la FSE en base (`statut_fse = VALIDEE`, montants, `liquidation_id`).
2. Publication d'un événement `fse.validee` sur Kafka.

Sans précaution, ces deux effets ne peuvent pas partager la même transaction ACID :
si Kafka est indisponible ou si le service plante entre les deux écritures, la FSE
est validée en base mais l'événement n'est jamais émis (ou inversement). Le downstream
(`ms-paiement`) rate l'événement et le paiement n'est jamais déclenché.

### Solution : patron Transactional Outbox

```
Request path                    Outbox Relay (scheduler)
─────────────────────────────   ──────────────────────────────────────
BEGIN TRANSACTION               SELECT … FOR UPDATE SKIP LOCKED
  UPDATE fse_pharmacy             → enveloppe JSON dans payload
  INSERT outbox_event           kafkaTemplate.send(…).get(ack_timeout)
COMMIT                          UPDATE published_at = now()
                                  (ou attempts++ / last_error si échec)
```

La table `outbox_event` fait partie du **même schéma PostgreSQL** que `fse_pharmacy`.
L'insert dans l'outbox et la mise à jour de la FSE se commitent dans la **même
transaction JPA**. Le relay lit l'outbox périodiquement et publie sur Kafka **en
dehors du chemin HTTP** : le producteur HTTP répond immédiatement sans dépendre de
la disponibilité du broker.

**Garantie :** at-least-once (le relay peut republier si le service plante après
l'ack Kafka mais avant l'update `published_at`). Le consommateur `ms-facturation-amo`
absorbe les doublons via `processed_event`.

---

## 2. Diagramme de séquence

```mermaid
sequenceDiagram
    actor Pharmacien
    participant API as POST /api/v1/fse/pharmacy
    participant DB as PostgreSQL
    participant Relay as OutboxRelayScheduler
    participant Kafka as Kafka (fse.validee)
    participant Conso as paiement.ordonne consumer

    Pharmacien->>API: POST dispensation (JWT)
    API->>DB: BEGIN TRANSACTION
    API->>DB: UPDATE fse_pharmacy SET statut_fse='VALIDEE'
    API->>DB: INSERT outbox_event (payload JSON, published_at=NULL)
    DB-->>API: COMMIT
    API-->>Pharmacien: 200 OK {statut_fse: "VALIDEE"}

    loop @Scheduled fixedDelay
        Relay->>DB: SELECT … FOR UPDATE SKIP LOCKED (batch)
        DB-->>Relay: ligne(s) outbox non publiées
        Relay->>Kafka: kafkaTemplate.send(fse_id, enveloppe)
        Kafka-->>Relay: ack (RecordMetadata)
        Relay->>DB: UPDATE outbox_event SET published_at=now()
    end

    Note over Relay,Kafka: En cas d'erreur broker :<br/>attempts++ / last_error enregistré<br/>→ retry au prochain tick

    Kafka->>Conso: paiement.ordonne (PAID | REJECTED)
    Conso->>DB: BEGIN TRANSACTION
    Conso->>DB: INSERT processed_event ON CONFLICT DO NOTHING
    Conso->>DB: SELECT fse_pharmacy WHERE fse_id = ?
    Conso->>DB: UPDATE fse_pharmacy SET statut_fse = 'PAID'|'REJECTED'
    Conso->>DB: INSERT payment_trace ON CONFLICT DO NOTHING
    DB-->>Conso: COMMIT
```

---

## 3. Schéma de base de données

### `outbox_event` (V10)

| Colonne          | Type            | Contrainte              | Description                              |
|------------------|-----------------|-------------------------|------------------------------------------|
| `id`             | UUID            | PK, default gen_random  | Identifiant unique de l'entrée outbox    |
| `aggregate_type` | VARCHAR(100)    | NOT NULL                | Ex. `FsePharmacy`                        |
| `aggregate_id`   | VARCHAR(255)    | NOT NULL                | `fse_id` de la FSE                       |
| `event_type`     | VARCHAR(100)    | NOT NULL                | `fse.validee`                            |
| `version`        | INT             | NOT NULL, default 1     | Version du contrat d'événement           |
| `payload`        | JSONB           | NOT NULL                | Enveloppe complète (voir §4)             |
| `created_at`     | TIMESTAMPTZ     | NOT NULL, default now() | Date de création de la ligne             |
| `published_at`   | TIMESTAMPTZ     | NULL                    | Remplie après ack Kafka                  |
| `attempts`       | INT             | NOT NULL, default 0     | Nombre de tentatives de publication      |
| `last_error`     | TEXT            | NULL                    | Dernier message d'erreur broker          |

Index : `ix_outbox_event_unpublished` sur `(created_at)` WHERE `published_at IS NULL`
(accélère le SELECT du relay).

### `processed_event` (V11)

| Colonne        | Type        | Contrainte              | Description                        |
|----------------|-------------|-------------------------|------------------------------------|
| `event_id`     | UUID        | PK                      | Clé de déduplication globale       |
| `event_type`   | VARCHAR(100)| NOT NULL                | `paiement.ordonne`                 |
| `processed_at` | TIMESTAMPTZ | NOT NULL                | Horodatage de premier traitement   |

### `payment_trace` (V11)

| Colonne             | Type           | Contrainte              | Description                          |
|---------------------|----------------|-------------------------|--------------------------------------|
| `id`                | BIGSERIAL      | PK                      | Clé technique                        |
| `fse_id`            | VARCHAR(255)   | NOT NULL, index         | FSE concernée                        |
| `payment_reference` | VARCHAR(255)   | NOT NULL, UNIQUE        | Référence de paiement (déduplication)|
| `status`            | VARCHAR(20)    | NOT NULL                | `PAID` ou `REJECTED`                 |
| `montant`           | NUMERIC(12,2)  | NULL                    | Montant reçu                         |
| `motif`             | TEXT           | NULL                    | Motif de rejet éventuel              |
| `event_id`          | UUID           | NOT NULL                | `event_id` de l'événement source     |
| `processed_at`      | TIMESTAMPTZ    | NOT NULL                | Horodatage d'insertion               |

---

## 4. Contrats d'événements

### 4.1 `fse.validee` — topic produit

Produit par `ms-facturation-amo`, clé Kafka = `fse_id`.

```json
{
  "event_id":    "a1b2c3d4-e5f6-7890-abcd-ef1234567890",
  "type":        "fse.validee",
  "version":     1,
  "occurred_at": "2026-11-29T19:00:00Z",
  "fse_id":      "FSE-CONS-DEMO-001",
  "ins":        "INS-MA-2026-88492014",
  "dispensation_id": "CONS-DEMO-001",
  "inpe":        "045123789",
  "date_soins":  "2026-11-28",
  "montant_total": 150.00,
  "base_tnr":    150.00,
  "part_amo_remboursee": 105.00,
  "code_ngap":   "CS-150",
  "actes_ngap":  ["CS-150"],
  "type_fse":    "CONSULTATION",
  "correlation_id": "corr-xyz-001"
}
```

Les champs `base_tnr`, `code_ngap`, `actes_ngap` et `part_amo_remboursee` sont des ajouts au contrat v1. Le lot 7 utilise la part AMO liquidée comme montant de paiement.
Sur les événements historiques, ils peuvent être absents. Si un port pharmacie externe
fournit un tarif sans code NGAP, `code_ngap` est nul et `actes_ngap` est vide.
Pour une consultation, `dispensation_id` contient l'identifiant de consultation.

Pour le scoreur, mapper `inpe` vers `inpe_praticien`, `date_soins` vers `date_soin`
et `montant_total` vers `montant_total_facture`. Transmettre `base_tnr` et `actes_ngap`
tels quels. L'enveloppe contient les identifiants techniques INS et INPE, à exclure des logs.
Lorsque `app.stubs.enabled=false`, l'écriture outbox est active même si le relais Kafka est désactivé.

### 4.2 `paiement.ordonne` — topic consommé

Produit par `ms-paiement`, consommé par `ms-facturation-amo` (groupe `ms-facturation-amo`).

```json
{
  "event_id":          "b2c3d4e5-f6a7-8901-bcde-f12345678901",
  "type":              "paiement.ordonne",
  "version":           1,
  "occurred_at":       "2026-11-29T20:00:00Z",
  "fse_id":            "LOT2BILL-PH-2026-00001",
  "payment_reference": "PAY-CNSS-2026-00042",
  "status":            "PAID",
  "montant":           24.50,
  "motif":             null
}
```

Valeurs de `status` : `PAID` (paiement accepté) ou `REJECTED` (paiement refusé).
En cas de rejet, `motif` contient le libellé de refus (ex. `"RIB invalide"`).

> **Distinction `REJETEE` vs `REJECTED`** :
> - `statut_fse = REJETEE` : rejet formel à la soumission (délai dépassé, droits fermés…) —
>   positionné par la couche HTTP avant validation.
> - `statut_fse = REJECTED` : refus de paiement par la caisse — positionné par le
>   consommateur `paiement.ordonne` après validation.

### Transitions autorisées

```
RECUE ──► VALIDEE ──► PAID
                 └──► REJECTED
RECUE ──► REJETEE
```

Toute autre transition (ex. `PAID → REJECTED`) est **ignorée avec log WARN** et
l'événement est enregistré dans `processed_event` (idempotence conservée).

---

## 5. Choix de conception

| Sujet | Choix | Justification |
|-------|-------|---------------|
| **At-least-once** | Oui (intentionnel) | Garantie Kafka native ; le consommateur absorbe les doublons via `processed_event` (clé PK unique). Exactly-once nécessiterait des transactions Kafka (overhead + complexité opérationnelle non justifiée ici). |
| **FOR UPDATE SKIP LOCKED** | Oui | Plusieurs instances du relay peuvent tourner en parallèle sans deadlock ni double-publication. |
| **Pas d'appel Kafka dans le chemin HTTP** | Oui | Découple la latence HTTP de la disponibilité du broker. Le producteur répond en < 50 ms même si Kafka est surchargé. |
| **`facturation.kafka.enabled`** | Flag global | Permet aux tests unitaires et aux développeurs sans Docker de travailler avec le stub NoOp sans changer de profil. |
| **DLT (Dead Letter Topic)** | `paiement.ordonne.DLT` | JSON malformé et statut inconnu (`InvalidPaymentEventException`) : straight-to-DLT sans retry. `fse_id` inconnu : 2 retries avec `FixedBackOff(100 ms)` puis DLT. Les erreurs transitoires (DB) sont retryées indéfiniment (Spring Kafka défaut). |
| **`processed_event` + `payment_reference` UNIQUE** | Double déduplication | `event_id` gère la rédelivery Kafka exacte. `payment_reference` UNIQUE gère le cas où deux événements *différents* portent la même référence de paiement (bug upstream). |
| **TransactionTemplate vs @Transactional** | `TransactionTemplate` | Évite de propager `@Transactional` sur `PostFsePharmacyService` dont les appels HTTP externes (identité, prescription, liquidation) doivent rester **hors transaction**. Diff minimal, sans impact sur le code du coéquipier. |

---

## 6. Comment démarrer localement

### Prérequis

- Docker Desktop actif
- Java 21+, Maven Wrapper disponible

### 1. Lancer l'infrastructure

```powershell
# Depuis ms-facturation-amo/
docker compose up -d

# Optionnel : interface graphique Kafka
docker compose --profile kafka-ui up -d
# → ouvrir http://localhost:8090
```

### 2. Démarrer le service avec Kafka activé

```powershell
$env:SPRING_PROFILES_ACTIVE = "dev"
$env:FACTURATION_KAFKA_ENABLED = "true"
./mvnw.cmd spring-boot:run
```

### 3. Lancer les tests (unitaires + Testcontainers)

```powershell
./mvnw.cmd verify
# Résultat attendu : Tests run: 102, Failures: 0, Errors: 0
# Les tests Testcontainers nécessitent Docker Desktop actif.
```

---

## 7. Résultats des tests

```
Tests run: 102, Failures: 0, Errors: 0, Skipped: 0 — BUILD SUCCESS
```

9 tests Testcontainers au total : 8 dans `KafkaOutboxAndConsumerIntegrationTest`
(contexte partagé Postgres + Kafka) et 1 dans `OutboxBrokerUnavailableIntegrationTest`
(conteneur Kafka dédié pausé/repris).

### Couverture des scénarios Testcontainers (Postgres 16 + Kafka KRaft)

| # | Classe | Scénario | Statut |
|---|--------|----------|--------|
| 1 | `KafkaOutbox…` | FSE + outbox atomic commit ; relay publie et set `published_at` | ✅ |
| 2 | `KafkaOutbox…` | Échec insert outbox → rollback FSE (`statut_fse` reste `RECUE`) | ✅ |
| 3 | `KafkaOutbox…` | Même `event_id` livré 2× → exactement 1 `payment_trace` + 1 changement de statut | ✅ |
| 4 | `KafkaOutbox…` | Même `payment_reference`, `event_id` différent → 1 trace seulement | ✅ |
| 5 | `KafkaOutbox…` | `fse_id` inconnu → `processed_event` rollback, message dans DLT | ✅ |
| 6 | `KafkaOutbox…` | JSON malformé + statut invalide → straight-to-DLT (zéro retry) | ✅ |
| 7 | `KafkaOutbox…` | `insertIgnore` retourne 1 (insert) puis 0 (doublon ignoré) | ✅ |
| 8 | `KafkaOutbox…` | Transition illégale PAID→REJECTED → WARN + ignoré, `processed_event` conservé | ✅ |
| 9 | `OutboxBroker…` | Broker indisponible → `attempts` incrémenté, livré dès le retour du broker | ✅ |

---

## 8. Limites connues

- **At-least-once** : en cas de crash du relay entre l'ack Kafka et l'update
  `published_at`, l'événement `fse.validee` est republié. Le consommateur downstream
  doit être idempotent (il l'est via `processed_event`, mais c'est une contrainte
  contractuelle à documenter aux équipes partenaires).
- **Partition unique** : les topics sont créés avec 1 partition par défaut. En
  production, augmenter le nombre de partitions pour paralléliser le relay et le
  consumer (adapter `KafkaInfrastructureConfiguration.NewTopic`).
- **Pas de monitoring** : aucune métrique Micrometer/Prometheus sur le lag outbox
  ni sur les DLT. À ajouter pour la production (`outbox_event WHERE published_at IS NULL`).
- **Schéma outbox non versionné** : si le contrat `fse.validee` évolue (ex. nouveau
  champ), il faut incrémenter `version` dans l'enveloppe et adapter les consommateurs
  avant de déployer le producteur.
- **Reset DB local** : les coéquipiers ayant appliqué V10 avant le merge doivent
  réinitialiser leur base locale (`docker compose down -v && docker compose up -d`).
