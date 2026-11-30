# Plan d'implémentation — LOT 2 / Membre 2 (révision après revue)

**Statut :** VALIDÉ (`GO` du Membre 2). Exécution en cours selon le §11.

**Décisions retenues au `GO` :** Q1 = MySQL pour `ms-identite-ins`, PostgreSQL pour `ms-facturation-amo` ; Q11 = `/fse/pharmacy` réservé à `PHARMACIEN` et `AGENT_AMO` ; Q13 = option (b), `FraudCheckPort` comme simple point d'extension, **aucun appel réel** à `ms-ia-fraude` ; Q14 = création de `doc/payloads/g1-ms-facturation-amo-pharmacy.json` autorisée ; toutes les autres questions conservent l'hypothèse de travail du plan.

**Périmètre :**
- Service A : `ms-identite-ins` — schéma `Patient`/`LocalIdentifier`, `POST /api/v1/ins/match`, `GET /api/v1/ins/{ins}`.
- Service B : `ms-facturation-amo` — `POST /api/v1/fse/pharmacy`.

---

## 1. Résumé de l'existant

### 1.1 `ms-identite-ins` — existant réel

| Élément | État constaté (chemins relatifs au module) |
|---|---|
| Build | Maven wrapper 3.10.2 (`.mvn/wrapper/maven-wrapper.properties`), `pom.xml` : Spring Boot **3.5.16**, Java **21**, Spring Cloud **2025.0.3**, `com.g1:ms-identite-ins:0.0.1-SNAPSHOT`. |
| Dépendances | `starter-web`, `starter-security`, OAuth2 Authorization Server + Resource Server, `starter-data-jpa`, `starter-validation`, `spring-session-jdbc`, Eureka client, actuator, **Flyway core + flyway-mysql**, **mysql-connector-j**. Tests : `spring-boot-starter-test`, `spring-security-test`, `spring-boot-testcontainers`, `testcontainers:mysql`, `junit-jupiter`. **Absents** : Lombok, MapStruct, Kafka, H2, springdoc, Resilience4j, driver PostgreSQL. |
| Base | **MySQL 8.4** (`docker-compose.yml` local, `identity_db`, port 3306), et non PostgreSQL. `application.yml` : `ddl-auto: validate`, `flyway.locations: classpath:db/migration`, URL avec `preserveInstants=true&connectionTimeZone=UTC`. |
| Migrations | `V1__oauth2_authorization_server_schema.sql`, `V2__spring_session_schema.sql`, `V3__lot3_identity_vigilance_schema.sql` (syntaxe **MySQL spécifique** : `ENGINE=InnoDB`, `BIT(1)`, `AUTO_INCREMENT`, `DATETIME(6)`). V3 contient déjà `patient`, `local_identifier`, `identity_merge_log`, `consent_record`, `dgsn_citizen`. Son commentaire ligne 8 dit explicitement : « shared with LOT 2, which owns POST /ins/match on this table ». |
| Entités | `entity/Patient.java` et `entity/LocalIdentifier.java` **existent déjà** et correspondent à V3. `Patient` : `id`, `ins` (unique), `cnie`, `nom`, `prenom`, `dateNaissance`, `sexe`, `statut` (`PROVISOIRE/VALIDEE/QUALIFIEE/FUSIONNEE`), `mergedIntoIns`, `organismeAmo`, `droitsOuverts`, `statutAld`, `localIdentifiers`. `LocalIdentifier` : `id`, `establishmentCode`, `ipp`, `patient` (côté propriétaire) ; unique `(establishment_code, ipp)`. Getters/setters explicites, pas de Lombok, pas de helper `addLocalIdentifier`. |
| Repositories | `PatientRepository` : `findByIns`, `findByCnieIgnoreCase` (retourne `Optional`), `existsByIns`. `LocalIdentifierRepository` : `findByPatient`, `findByEstablishmentCodeAndIpp`. |
| Endpoints LOT 2 | `web/PatientController.java` expose déjà `GET /api/v1/ins/{ins}`, `GET /api/v1/ins/by-cnie/{cnie}` et **`POST /api/v1/ins/match`** — mais ce dernier prend un `Map<String,String>`, ne lit que `cnie`, fait un lookup exact et renvoie un 404 vide sinon. `match_status` est codé en dur à `MATCH_DETERMINISTE_CNIE` pour **toutes** les réponses. |
| Sécurité | Spring Authorization Server (`security/AuthorizationServerConfig.java`) + Resource Server (`security/ResourceServerConfig.java`). Règles : `POST /api/v1/ins/match` = authentifié ; `GET /api/v1/ins/**` = authentifié ; merge/history réservés à `RECEPTIONNISTE/AGENT_AMO/AGENT_AGENCE` ; consent `PUT` à `PATIENT/RECEPTIONNISTE`. `ROLE` contient `PHARMACIEN`, `AGENT_AMO`, `MEDECIN`, `PATIENT`, `CHERCHEUR`, etc. Les en-têtes `X-Actor-*` fournis par le client sont explicitement ignorés. |
| Corrélation | `security/CorrelationIdFilter.java` : **unique canonique `X-Correlation-ID`** (avec tiret), génère un UUID si absent, MDC `correlationId`, renvoie l'en-tête dans la réponse, `@Order(HIGHEST_PRECEDENCE)`. |
| Erreurs | `web/ApiException`, `web/dto/ErrorResponse(code, message)`, `web/GlobalExceptionHandler` (400 `VALIDATION_ERROR`, `MISSING_PARAMETER`, `MALFORMED_REQUEST`, 403 `FORBIDDEN`). Les 404 de `PatientController` n'ont **pas** de corps JSON. |
| Configuration props | `MsIdentiteInsApplication` porte `@ConfigurationPropertiesScan("com.g1.msidentiteins.config")` : une classe de properties **hors de `config` n'est pas enregistrée**. |
| Tests | `AuthorizationServerIntegrationTest`, `Lot3EndpointsIntegrationTest`, `AccessTokenCustomizerTest`, `SigningKeysTest`, `support/TestDatabase.java` (Testcontainers **MySQL 8.4** ou `IT_DB_*`, sinon `@EnabledIf` désactive la classe). HTTP réel via `java.net.http.HttpClient`, JWT mintés localement. Aucun test de `/match`. |
| Données de dev | `config/DevDataSeeder.java` : patient `INS-MA-2026-88492014` (CNIE `AB123456`, 2 IPP `CHU_RABAT/IPP-104`, `CHU_CASA/IPP-872`, ALD=false) **et un doublon `INS-MA-2026-88492099` avec le MÊME CNIE `AB123456`** (provisoire, `CLINIQUE_AGDAL/IPP-309`) ; patient `INS-MA-2026-77120345` (ALD=true). |
| Hors périmètre présent | `ConsentService`, `IdentityLifecycleService` (merge/split idempotent), `DgsnService`, `DgsnMockController` (`GET /api/v1/ins/mock-dgsn/verify`) : **ne pas modifier** (Membre 3). |

### 1.2 `ms-facturation-amo` — existant réel

- Le dossier contient **un seul fichier** : `README.md`. **Aucun** `pom.xml`, wrapper Maven, `src/`, config, migration, test, Dockerfile.
- `README.md` annonce `GET /health` et `POST /api/v1/fse/liquidate`, NGAP/INPE/TNR, parts AMO 70/90/100 %, transmission à `ms-ia-fraude`. **Aucun code correspondant n'existe.**
- `doc/payloads/g1-ms-facturation-amo.json` définit le contrat de `/liquidate` (actes NGAP, `statut_liquidation`) ; aucun contrat de dispensation pharmacie n'existe dans le dépôt. `ms-pharmacy-sentinel/README.md` ne décrit que la collecte quotidienne par province/classe (port 8004, route `/api/v1/sentinel/**`).
- UI : `g1-portal-ui/src/types.ts` impose `statut_liquidation ∈ RECUE | EN_COURS_ANALYSE_IA | LIQUIDEE | EN_REVUE_HUMAINE | REJETEE`. `g1-portal-ui/src/api.ts` appelle `GET /api/v1/fse/patient/{ins}` et `POST /api/v1/ins/match` avec `{ cnie?, nom?, prenom? }` ; `ReceptionistView.tsx` n'envoie que `{ cnie }`. Côté `/match`, l'UI attend un objet `PatientCard` **plat**. **L'UI n'envoie aucun en-tête `Authorization`** : ses appels sont déjà rejetés par la sécurité actuelle du gateway (dépendance Membre 1/7, voir Q16).
- `doc/payloads/g1-ms-ia-fraude.json` attend `inpe_praticien`, `date_soin`, `montant_total_facture`, `actes_ngap`, absents du contrat pharmacie proposé (voir Q13).

### 1.3 Transverse

- `api-gateway/src/main/resources/application.yml` contient déjà les routes `lb://ms-facturation-amo` → `/api/v1/fse/**`, `lb://ms-identite-ins` → `/api/v1/ins/**`, `lb://ms-pharmacy-sentinel` → `/api/v1/sentinel/**`. Les chemins sont transmis tels quels ; JWT exigé sur toutes les routes métier ; `Authorization` transmis sans modification.
- Le gateway **ne génère pas** et **ne supprime pas** `X-Correlation-ID` : il transmet les en-têtes clients. En revanche sa CORS n'autorise que `Authorization, Content-Type` (`CorsProperties.java`) : la corrélation ne peut pas être envoyée par le navigateur sans accord du Membre 1 (Q20).
- `service-registry` = Eureka (8761). `ms-identite-ins` s'y enregistre ; `ms-facturation-amo` devra s'y enregistrer sous le nom exact `ms-facturation-amo`.
- Aucun appel HTTP interservices applicatif n'existe encore. Aucun Kafka, aucun outbox, aucun Keycloak (le README mentionne Keycloak, l'implémentation réelle est Spring Authorization Server).
- Le `docker-compose.yml` racine est vide (`services: {}`), tous les blocs sont commentés (Membre 1).

### 1.4 Incohérences / ambiguïtés bloquantes

1. **PostgreSQL demandé dans le brief, MySQL effectif dans `ms-identite-ins`** (V1–V3, driver, docker-compose local, `TestDatabase`). Voir Q1.
2. `/match` existe déjà mais est trivial ; l'UI dépend de sa forme de réponse plate et n'envoie pas de JWT. Voir Q7/Q16.
3. Le jeu de dev contient **deux INS avec le même CNIE** : `findByCnieIgnoreCase` retournant un `Optional` lève `IncorrectResultSizeDataAccessException` (HTTP 500) sur `/by-cnie` et sur `/match`. À traiter explicitement (§5.1).
4. Aucun contrat de dispensation Pharmacy Sentinel, aucun contrat de prescription, aucun contrat `LiquidationService`, aucun contrat d'événement `fse.validee`. Voir Q3/Q4/Q9/Q10.
5. `doc/payloads/g1-ms-identite-ins.json` documente `GET /api/v1/ins/resolve?cnie=...` qui **n'existe pas** ; ne pas le créer sans accord (hors périmètre).
6. En-tête demandé `X-CorrelationID` vs existant `X-Correlation-ID`. Voir Q12.
7. `ms-facturation-amo` n'ayant aucun build, le socle doit être créé ; il sera **partagé** avec le Membre 1 (`/fse/consultation`) et le Membre 6 (liquidation) : les matchers de sécurité et la table FSE doivent être conçus sans casser leurs routes (Q19).
8. `/match` et `GET /ins/{ins}` sont aujourd'hui « authentifié » et exposent CNIE/nom/date de naissance/IPP à tout rôle, y compris `PATIENT`/`CHERCHEUR`. Durcissement RBAC à arbitrer (Q16).

---

## 2. Hypothèses & questions ouvertes

> **Aucune de ces questions n'est tranchée.** Les valeurs proposées sont des hypothèses de travail, à remplacer par vos réponses avant le premier commit de code.

| # | Question | Hypothèse de travail si aucune réponse | Impact |
|---|---|---|---|
| **Q1** | Le brief dit PostgreSQL ; le service identité est MySQL (V1–V3 spécifiques). Rester sur MySQL pour `ms-identite-ins`, PostgreSQL uniquement pour le nouveau `ms-facturation-amo` ? Ou migrer V1–V3 vers PostgreSQL ? | **MySQL** pour identité (aucune réécriture V1–V3), **PostgreSQL** pour facturation (nouvelle DB dédiée). | Migrations, drivers, tests. |
| **Q2** | Format exact de l'INS (regex, clé de contrôle) ; faut-il **créer** un INS si aucun patient ne correspond ? | Validation souple `^[A-Z0-9-]{8,64}$` ; **aucune création** → `404 INS_INTROUVABLE`. | Faux doublons MPI. |
| **Q3** | JSON exact émis par Pharmacy Sentinel (noms de champs, identifiant unique, HTTP vs Kafka) ? | Schéma §4.3 (`dispensation_id`, `fse_id`, `ins`, `prescription_reference`, `code_produit`, `quantite`, `montant_facture`, `pharmacie`, `inpe_pharmacien`). Mapping isolé dans un DTO. | Contrat d'entrée. |
| **Q4** | Qui possède la validation de prescription et quel contrat ? (`EXPECTED-services-transversaux.json` ne décrit que `Encounter`, pas `MedicationRequest`.) | Port `PrescriptionVerificationPort` + stub de dev validant le format `ORD-YYYY-NNNNN` ; **aucune autorisation inventée**, question bloquante pour la prod. | Rejets indus / faux positifs. |
| **Q5** | Pondérations et seuils validés ? | `nom 0.35 / prenom 0.25 / dateNaissance 0.30 / sexe 0.10` ; certain ≥ **0.92**, possible 0.70–0.919, écart d'ambiguïté 0.05. Paramétrable via `IDENTITY_MATCH_*`. (0.92 permet d'atteindre le seuil avec un nom seulement phonétiquement égal : max théorique 0.9475.) | Taux de faux positifs. |
| **Q6** | Un match probabiliste ≥ 0.92 peut-il **attacher automatiquement** un IPP ? | **Déterministe seulement** ; probabiliste = informatif, sans écriture (fusion = Membre 3). | Risque de mauvaise attache. |
| **Q7** | Format de réponse `/match` : conserver `PatientCardResponse` plat (compat UI) ou enveloppe riche ? | **Conserver la forme plate et enrichie** ; `AMBIGU` → 422 avec un DTO dédié `MatchAmbiguityResponse(code, message, candidats)`, sans renvoyer de patient arbitraire. | Compatibilité UI. |
| **Q8** | `statut_ald` : booléen suffisant ou objet daté ? | Booléen existant suffisant ; exposition inchangée. | Calcul 100 % ALD (Membre 6). |
| **Q9** | Contrat de `LiquidationService` (Membre 6) : signature, synchronicité, calcul, statut retourné ? | Port synchrone `LiquidationPort.liquidate(LiquidationCommand) → LiquidationResult`. Stub sûr en dev/test (§6.8) ; absence du port en prod = échec au démarrage. | Intégration. |
| **Q10** | Contrat outbox `fse.validee` (Membre 4) : topic, clé, payload ; les dispensations pharmacie doivent-elles l'émettre ? | Port `FseValidatedEventPublisher` + `NoOp...` en dev/test. L'adapter réel écrira une ligne d'outbox dans la transaction locale (aucun dépendance Kafka ici). | Événement / exactly-once. |
| **Q11** | Rôles pour `/fse/pharmacy` (`PHARMACIEN`, `AGENT_AMO`, `MEDECIN` ?) et durcissement de `/match` ? | Pharmacy : `PHARMACIEN`, `AGENT_AMO` ; `/match` reste authentifié **tant que Q16 n'est pas tranchée** (ne pas modifier `ResourceServerConfig.java`, Membre 3). | RBAC. |
| **Q12** | `X-Correlation-ID` (existant) ou `X-CorrelationID` (demandé) ? | **Canonique unique `X-Correlation-ID`**, pas d'alias (le filtre existant reste inchangé). Ajout CORS à demander au Membre 1 (Q20). | Traçabilité. |
| **Q13** | Le flux pharmacie passe-t-il par `ms-ia-fraude` avant liquidation ? Mapping des champs du fixture ? | Port `FraudCheckPort` optional ; stub `ACCEPTE` en dev/test ; en prod, `REJETE` est **bloquant** et persiste `REJETEE`. Choisir (a) appel réel avec mapping ou (b) simple point d'extension sans statut `EN_COURS_ANALYSE_IA`. | Pipeline / statuts. |
| **Q14** | Autorisation de créer `doc/payloads/g1-ms-facturation-amo-pharmacy.json` (convention `g<numéro>-ms-<service>`, ici G1) ? | Oui lors de l'implémentation ; **rien hors `doc/plan-lot2-member2.md` maintenant**. | Documentation. |
| **Q15** | Dépendances de matching acceptées (commons-codec, `pg_trgm`) ? | **Aucune** pour le matching (Java pur). Les seules dépendances ajoutées sont le pilote/Flyway PostgreSQL et Testcontainers PostgreSQL, nécessaires au nouveau service (Q1). | Empreinte dépendances. |
| **Q16** | Qui décide du RBAC de `/match` et `GET /ins/{ins}` ? Quel token pour l'appel service-à-service : bearer utilisateur ou `client_credentials` ? L'UI doit-elle être corrigée par le Membre 7 ? | Bearer utilisateur propagé ; ajout optionnel d'un endpoint minimal `GET /api/v1/ins/{ins}/eligibility` (INS + `droits_ouverts` + `statut_ald` + `organisme_amo` uniquement) pour éviter d'exposer la fiche complète. Sans correction UI, `/match` reste injoignable depuis le portail. | Sécurité, compatibilité. |
| **Q17** | Base légale / consentement (`care_allowed`) et durée de rétention des actes pharmacie (Loi 09-08) ? | Traitement de soin considéré comme base légale ; **aucun** appel à `GET /ins/{ins}/consent` pour l'instant. Port optionnel `ConsentCheckPort` (fail-closed si activé). | Conformité. |
| **Q18** | Propriétaire et contrat de validation de prescription en production (Q4) ; que valide exactement le stub ? | Stub = format + liste d'autorisation configurée, jamais une décision métier réelle. | Décision métier. |
| **Q19** | Qui possède les montants / `statut_liquidation` dans le schéma (Membre 6) ? Faut-il stocker `liquidation_id` plutôt que les montants ? Le Membre 1 doit-il être informé du socle partagé `/fse/**` ? | Colonnes nullable + `liquidation_id` ; `SecurityConfig` par route pour ne pas casser `/fse/consultation`. | Propriété du schéma. |
| **Q20** | Le Membre 1 ajoute-t-il `X-Correlation-ID` à `CORS_ALLOWED_HEADERS` du gateway ? | Non prévu dans ce lot ; corrélation **par saut** côté navigateur, bout-en-bout pour les appels serveur-à-serveur. | Observabilité. |
| **Q21** | Le contrôle CNIE via DGSN doit-il être un appel au mock du Membre 3 ou une simple lecture de `dgsn_citizen` ? | Aucun appel DGSN dans le matching de ce lot ; cohérence CNIE limitée au veto « CNIE différent ». | Faux positifs. |

Hypothèses structurantes supplémentaires :
- `ms-facturation-amo` sera Spring Boot Maven Java 21, port 8002, nom Eureka `ms-facturation-amo`, Resource Server JWT (`issuer`/`audience` alignés sur le gateway, `audience = platform-api`), convertisseur `roles` → `ROLE_*` répliqué localement, en-têtes `X-Actor-*` ignorés.
- Aucun nom, prénom ni CNIE n'est persisté dans `ms-facturation-amo` ; seuls INS, références et données d'acte nécessaires au calcul.
- Aucun fichier des autres membres n'est modifié (gateway, compose racine, `.env.example`, `ConsentService`, `IdentityLifecycleService`, `Dgsn*`, outbox/Kafka/Resilience4j/seeds, UI, moteur TNR/NGAP).

---

## 3. Modèle de données

### 3.1 `ms-identite-ins` — tables existantes (V3), **non recréées**

`patient` : `id BIGINT AUTO_INCREMENT PK`, `ins VARCHAR(64) UNIQUE NOT NULL`, `cnie VARCHAR(16)`, `nom VARCHAR(80) NOT NULL`, `prenom VARCHAR(80) NOT NULL`, `date_naissance DATE`, `sexe VARCHAR(16)`, `statut VARCHAR(24) NOT NULL`, `merged_into_ins VARCHAR(64)`, `organisme_amo VARCHAR(32)`, `droits_ouverts BIT(1) NOT NULL DEFAULT 0`, `statut_ald BIT(1) NOT NULL DEFAULT 0`. Index existant : `ix_patient_cnie`.

`local_identifier` : `id BIGINT AUTO_INCREMENT PK`, `establishment_code VARCHAR(64) NOT NULL`, `ipp VARCHAR(64) NOT NULL`, `patient_id BIGINT NOT NULL` (FK → `patient.id`), `UNIQUE (establishment_code, ipp)`.

**Aucune modification de colonne** (`ddl-auto: validate` reste vert). Migration prévue :
`src/main/resources/db/migration/V4__lot2_matching_indexes.sql`
```sql
-- LOT 2: candidate prefilter for POST /api/v1/ins/match (MySQL 8.4, same dialect as V1-V3).
CREATE INDEX ix_patient_sexe_dob ON patient (sexe, date_naissance);
CREATE INDEX ix_local_identifier_patient ON local_identifier (patient_id);
```
`ix_patient_sexe_dob` met l'égalité (`sexe`) en tête et la plage (`date_naissance`) ensuite. `ix_patient_statut` est écarté (inégalité + faible cardinalité). Le CNIE est recherché en **exact uppercase** (`findByCnie`) pour utiliser `ix_patient_cnie` ; `IgnoreCase` génère `UPPER(cnie)` et rend l'index inutilisable — il n'est conservé que pour la compatibilité de l'ancien endpoint `/by-cnie`, déplacé vers une méthode `findAllByCnie`.

Préfiltrage : `findCandidates(String sexe, LocalDate from, LocalDate to, IdentityStatus excludedStatus, Pageable)` sur `date_naissance BETWEEN from AND to`, `sexe = ?` (si fourni), `statut <> excludedStatus` ; filtrage par nom **en Java**. Aucune colonne `nom_recherche`, aucun `pg_trgm` (Q15).

Si Q1 imposait PostgreSQL, V1–V3 devraient être réécrits en amont ; ce n'est pas l'hypothèse retenue.

### 3.2 `ms-facturation-amo` — nouvelle base PostgreSQL `facturation_amo`

Migration : `src/main/resources/db/migration/V1__fse_pharmacy_schema.sql` (Flyway + `flyway-database-postgresql` + `org.postgresql:postgresql`), `ddl-auto: validate`.

```sql
CREATE TABLE fse_pharmacy (
    id                     BIGSERIAL PRIMARY KEY,
    fse_id                 VARCHAR(64)   NOT NULL UNIQUE,
    dispensation_id        VARCHAR(64)   NOT NULL,
    idempotency_key        VARCHAR(128)  NOT NULL,
    payload_hash           CHAR(64)      NOT NULL,       -- SHA-256 du payload canonique
    source_system          VARCHAR(32)   NOT NULL DEFAULT 'PHARMACY_SENTINEL',
    ins                    VARCHAR(64)   NOT NULL,
    prescription_reference VARCHAR(64)   NOT NULL,
    date_dispensation      DATE          NOT NULL,
    code_produit           VARCHAR(32)   NOT NULL,
    quantite               INTEGER       NOT NULL CHECK (quantite > 0),
    montant_facture        NUMERIC(12,2) NOT NULL CHECK (montant_facture >= 0),
    establishment_code     VARCHAR(64),
    organisme_amo          VARCHAR(32),
    inpe_pharmacien        VARCHAR(32),
    statut_fse             VARCHAR(24)   NOT NULL,       -- RECUE|VALIDEE|REJETEE
    statut_liquidation     VARCHAR(32),                  -- enum UI / Membre 6
    error_code             VARCHAR(32),
    liquidation_id         VARCHAR(64),
    base_tnr               NUMERIC(12,2),
    taux_amo_applique      NUMERIC(6,4),
    part_amo_remboursee    NUMERIC(12,2),
    reste_a_charge         NUMERIC(12,2),
    mode                   VARCHAR(16)   NOT NULL DEFAULT 'REAL', -- REAL | STUB
    correlation_id         VARCHAR(64),
    created_at             TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at             TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT uk_fse_pharmacy_source_idempotency UNIQUE (source_system, idempotency_key)
);
CREATE INDEX ix_fse_pharmacy_ins ON fse_pharmacy (ins);
CREATE INDEX ix_fse_pharmacy_prescription ON fse_pharmacy (prescription_reference);
CREATE INDEX ix_fse_pharmacy_created_at ON fse_pharmacy (created_at);
```

- `libelle_produit` est volontairement omis (minimisation des données, Q17) ; `code_produit` suffit.
- `idempotency_key` = en-tête `Idempotency-Key` ou, à défaut, `dispensation_id`. `payload_hash` permet de détecter un rejeu avec payload différent → 409.
- Les montants et `statut_liquidation` sont nullable tant que le Membre 6 n'a pas fourni son contrat (Q9/Q19) ; `liquidation_id` référence la source de vérité si elle reste chez le Membre 6.
- Aucune table d'outbox ici : l'adapter fourni par le Membre 4 écrira sa table via le port (Q10).

---

## 4. Contrats d'API

Convention : `snake_case` via `@JsonProperty`, erreurs `{ "code", "message" }`, aucun PII dans `message`.

### 4.1 `POST /api/v1/ins/match`

Remplace la méthode actuelle par `MatchController` + `IdentityMatchService`. Accepte les champs de l'UI (`cnie` seul inclus) et les champs étendus.

Requête (exemple complet) :
```json
{
  "cnie": "ab123456",
  "ins": "INS-MA-2026-88492014",
  "nom": "ALAMI",
  "prenom": "Youssef",
  "date_naissance": "1988-04-12",
  "sexe": "M",
  "local_identifier": { "establishment_code": "CHU_RABAT", "ipp": "IPP-104" }
}
```
Au moins un identifiant (`ins`, `cnie`, `local_identifier`) ou `nom` + `date_naissance` est requis.

Réponse 200 (hypothèse Q7 = forme plate conservée et enrichie) :
```json
{
  "ins": "INS-MA-2026-88492014",
  "cnie": "AB123456",
  "nom": "ALAMI",
  "prenom": "Youssef",
  "nom_complet": "ALAMI Youssef",
  "date_naissance": "1988-04-12",
  "sexe": "M",
  "statut": "QUALIFIEE",
  "merged_into_ins": null,
  "organisme_amo": "CNSS",
  "droits_ouverts": true,
  "statut_ald": false,
  "ipps": [
    { "establishment_code": "CHU_RABAT", "ipp": "IPP-104" },
    { "establishment_code": "CHU_CASA", "ipp": "IPP-872" }
  ],
  "match_status": "MATCH_DETERMINISTE_CNIE",
  "match_score": 1.0
}
```
Table canonique des décisions (un seul jeu de statuts) :

| Situation | `match_status` | HTTP | Corps |
|---|---|---|---|
| INS exact (après résolution des fusions) | `MATCH_DETERMINISTE_INS` | 200 | PatientCard enrichi |
| CNIE exact, unique ou désambiguïsé | `MATCH_DETERMINISTE_CNIE` | 200 | PatientCard enrichi |
| IPP exact, sans conflit | `MATCH_DETERMINISTE_IPP` | 200 | PatientCard enrichi |
| Probabiliste ≥ 0.92, candidat unique | `MATCH_PROBABLE_CERTAIN` | 200 | PatientCard enrichi (sans écriture IPP) |
| 0.70 ≤ score < 0.92 | `MATCH_POSSIBLE` | 200 | PatientCard enrichi (sans écriture) |
| ≥ 0.70 mais ≥ 2 candidats à < 0.05 | `AMBIGU` | 422 | `MatchAmbiguityResponse { code: "MATCH_AMBIGU", message, candidats: [{ins, score, raison}] }` |
| Aucun candidat / < 0.70 | — | 404 | `ErrorResponse { code: "INS_INTROUVABLE" }` |
| Critères insuffisants | — | 400 | `ErrorResponse { code: "VALIDATION_ERROR" }` |
| IPP revendiqué par un autre INS | — | 409 | `ErrorResponse { code: "IPP_CONFLIT" }` |

`401` / `403` : `UNAUTHENTICATED` / `FORBIDDEN`.

### 4.2 `GET /api/v1/ins/{ins}`

Même forme que ci-dessus sans `match_score`, avec `match_status = "RESOLUTION_INS"` (valeur ajoutée à l'enum ci-dessus). Si `Patient.statut == FUSIONNEE` et `mergedIntoIns` renseigné, suivre la chaîne (max 3 sauts, détection de cycle → `409 INS_CYCLE`) et renvoyer le patient cible avec `merged_into_ins` renseigné.

Codes : `200`, `400 INS_INVALIDE`, `401`, `403`, `404 INS_INTROUVABLE` **avec corps JSON** (changement par rapport au 404 vide actuel).

Option proposée (Q16) : `GET /api/v1/ins/{ins}/eligibility` → `{ "ins", "statut", "droits_ouverts", "statut_ald", "organisme_amo" }`, sans CNIE/nom/IPP, utilisé par `ms-facturation-amo`. À valider avant implémentation.

`GET /api/v1/ins/by-cnie/{cnie}` (utilisé en fallback UI) doit retourner 200 si unique, `409 CNIE_AMBIGU` si plusieurs patients partagent le CNIE (cas du seed), au lieu d'un 500.

### 4.3 `POST /api/v1/fse/pharmacy`

Requête (hypothèse Q3) :
```json
{
  "dispensation_id": "DISP-2026-00417",
  "fse_id": "FSE-PH-2026-00417",
  "ins": "INS-MA-2026-77120345",
  "prescription_reference": "ORD-2026-00318",
  "date_dispensation": "2026-11-28",
  "code_produit": "CIP-3400930123456",
  "quantite": 2,
  "montant_facture": 24.50,
  "establishment_code": "PHARMACIE_RABAT_014",
  "organisme_amo": "CNOPS",
  "inpe_pharmacien": "INPE-PH-00881"
}
```
En-têtes : `Authorization: Bearer <JWT>`, `X-Correlation-ID`, `Idempotency-Key` (optionnel, sinon `dispensation_id`).

Réponse 200 (création ou rejeu) :
```json
{
  "fse_id": "FSE-PH-2026-00417",
  "dispensation_id": "DISP-2026-00417",
  "ins": "INS-MA-2026-77120345",
  "statut_fse": "VALIDEE",
  "statut_liquidation": "EN_COURS_ANALYSE_IA",
  "base_tnr": 20.00,
  "taux_amo_applique": 1.0,
  "part_amo_remboursee": 20.00,
  "reste_a_charge": 4.50,
  "idempotent": false,
  "mode": "STUB",
  "correlation_id": "0f1d..."
}
```
Le calcul réel vient de `LiquidationPort` (Membre 6). `statut_liquidation` respecte l'enum UI : `RECUE | EN_COURS_ANALYSE_IA | LIQUIDEE | EN_REVUE_HUMAINE | REJETEE`. En mode stub : `statut_fse = RECUE`, `statut_liquidation = EN_ATTENTE_LIQUIDATION`, montants **null**, `mode = "STUB"`, aucun événement émis. Statut 200 retenu pour les deux cas (création et rejeu) ; **aucun** en-tête `Location` (route de relecture non implémentée dans ce lot). Justification : le nouveau contrat Q14, pas le fixture `/liquidate` existant.

| HTTP | `code` | Cas |
|---|---|---|
| 400 | `VALIDATION_ERROR` | JSON invalide, champ manquant, format date/INS, quantité ≤ 0. |
| 401 / 403 | `UNAUTHENTICATED` / `FORBIDDEN` | JWT absent/invalide, rôle non autorisé. |
| 404 | `INS_INCONNU` | Réponse 404 de `ms-identite-ins`. |
| 409 | `CONFLIT_IDEMPOTENCE` | Même clé mais `payload_hash` différent. |
| 422 | `PRESCRIPTION_INVALIDE` | `PrescriptionVerificationPort` rejette. |
| 422 | `DROITS_FERMES` | `droitsOuverts = false`. |
| 422 | `CONSENTEMENT_REFUSE` | Si `ConsentCheckPort` activé et `care_allowed = false` (Q17). |
| 502 / 504 | `INS_SERVICE_INDISPONIBLE` / `INS_SERVICE_TIMEOUT` | Appel identité indisponible / timeout. |
| 503 | `LIQUIDATION_INDISPONIBLE` | Port absent ou en échec. |
| 500 | `ERREUR_INTERNE` | Message générique, sans détail d'exception. |

Les codes amont de `ms-identite-ins` sont tous mappés (`400 INS_INVALIDE` → 400, `401/403` → 401/403, `404` → 404, `5xx`/timeout → 502/504).

---

## 5. Algorithme de matching (`IdentityMatchService`)

### 5.1 Règles déterministes — ordre de priorité figé

1. **`INS` exact** : `trim + toUpperCase(Locale.ROOT)` ; résolution des INS fusionnés (§4.2) → `MATCH_DETERMINISTE_INS`, score 1.0.
2. **CNIE exact** : `trim + uppercase` puis `findByCnie` (indexé). Si plusieurs lignes (cas `AB123456` du seed) : charger `findAllByCnie`, désambiguïser par (a) accord avec un `local_identifier` fourni, puis (b) `QUALIFIEE > VALIDEE > PROVISOIRE` ; si l'égalité persiste → `422 MATCH_AMBIGU` avec les INS candidats, **aucune écriture**. Si un seul patient → `MATCH_DETERMINISTE_CNIE`, score 1.0.
3. **IPP exact** via `findByEstablishmentCodeAndIpp` (`trim + uppercase`) :
   - si un patient a déjà été retenu aux étapes 1–2 et que l'IPP pointe vers un **autre** patient → `409 IPP_CONFLIT` (pas de sélection silencieuse de l'autre patient) ;
   - sinon → `MATCH_DETERMINISTE_IPP`, score 1.0.
4. Aucun déterministe → scoring probabiliste. Le veto IPP de §5.3 ne s'applique qu'à ce chemin.

Le CNIE « volé » (`ST999999` dans le seed) ne doit pas produire de match déterministe automatique : si Q21 retient l'utilisation de `dgsn_citizen`, un statut `STOLEN` force `MATCH_AMBIGU` ; sinon le veto CNIE différent de §5.3 s'applique.

### 5.2 Normalisation (`NameNormalizer`, Java pur)

- `trim`, `toUpperCase(Locale.ROOT)`, `Normalizer.normalize(..., NFKD)`, suppression des diacritiques (`\p{M}`) et de la ponctuation, unification des espaces.
- Table explicite et testable de translittérations arabe/français : `EL|AL|AL- → AL`, `BIN|BEN|BN → BEN`, `IDRISSY → IDRISSI`, `HADAD/HADDAD`, `AISSA/AYSSA`, `OU/EE`. Aucune dépendance externe (Q15).
- Clé phonétique = nom normalisé sans espaces ; l'affichage conserve la forme d'origine.
- Dates : `LocalDate` parsé strictement (`ISO_LOCAL_DATE`), tolérance ±1 jour.

### 5.3 Score probabiliste

```
score = Σ(weight_i × sim_i) / Σ(weight_i des champs renseignés)
poids : nom 0.35 | prenom 0.25 | date_naissance 0.30 | sexe 0.10
```
- `sim(nom)` / `sim(prenom)` : normalisé identique → 1.0 ; clé phonétique identique → 0.85 ; sinon Levenshtein normalisé `1 - distance / max(longueurs)`, retenu si ≥ 0.60, sinon 0.0 (implémentation interne `Similarity.levenshtein`).
- `sim(date_naissance)` : égale → 1.0 ; ≤ 1 jour → 0.8 ; même année → 0.5 ; sinon 0.0. Date absente → poids redistribué sur les champs présents.
- `sim(sexe)` : identique → 1.0 ; différent et les deux renseignés → **veto** (score plafonné à 0.50).
- **Veto CNIE** : CNIE requête et candidat non vides et différents → score plafonné à 0.50.
- **Veto IPP** : IPP fourni et déjà rattaché à un autre patient → pas de match avec ce candidat ; le conflit global reste `409` (§5.1.3).
- Préfiltrage `findCandidates(sexe, dob-1an, dob+1an, FUSIONNEE, Pageable)`, max 200 candidats ; filtrage par nom en Java. Sans date ni identifiant → 400.

### 5.4 Seuils et décision

| Score / situation | Décision | Écriture |
|---|---|---|
| Règle déterministe unique | `MATCH_DETERMINISTE_*` | Attachement IPP autorisé (§5.5) |
| ≥ 0.92, candidat unique | `MATCH_PROBABLE_CERTAIN` | **Aucune** (Q6) |
| 0.70 – 0.919 | `MATCH_POSSIBLE` | Aucune |
| ≥ 2 candidats à < 0.05 d'écart au-dessus de 0.70 | `AMBIGU` (422) | Aucune |
| < 0.70 / aucun candidat | 404 `INS_INTROUVABLE` | Aucune |

Propriétés dans `config/IdentityMatchProperties.java` (impérativement dans `config`, car `@ConfigurationPropertiesScan` ne couvre que ce package) avec `@DefaultValue` : `certain = 0.92`, `possible = 0.70`, `ambiguity-gap = 0.05`, `max-candidates = 200` ; surcharge par `IDENTITY_MATCH_*` sans modifier `application.yml`.

### 5.5 Attachement IPP et conflits inter-hôpitaux

- `@Transactional` : relecture via `@Lock(LockModeType.PESSIMISTIC_WRITE) @Query("select p from Patient p where p.id = :id")` + `@QueryHints(@QueryHint(name="jakarta.persistence.lock.timeout", value="3000"))` (méthode `findByIdForUpdate`, **pas** un nom dérivé Spring Data).
- Création explicite sur le côté propriétaire : `LocalIdentifier li = new LocalIdentifier(...); li.setPatient(patient); localIdentifierRepository.save(li);` — ajouter seulement à `patient.getLocalIdentifiers()` ne persisterait pas le lien (`mappedBy`).
- Couple déjà rattaché au même patient → réponse idempotente, aucune écriture. Couple rattaché à un autre patient → `409 IPP_CONFLIT`; traduction de `DataIntegrityViolationException` en 409.
- Un IPP d'un hôpital coexiste avec d'autres IPP du même INS ; l'unicité porte bien sur `(establishment_code, ipp)`.
- Aucune écriture sur `MATCH_POSSIBLE`, `MATCH_PROBABLE_CERTAIN` ou `AMBIGU` (fusion = Membre 3).

---

## 6. Logique du endpoint pharmacie (`PostFsePharmacyService`)

Les appels externes sont **hors** des transactions JDBC ; les transactions sont courtes et ne couvrent que les écritures.

1. **Validation locale** (`@Valid`) : champs obligatoires, dates, montants, quantité > 0, format INS. → 400.
2. **Idempotence** : `findBySourceSystemAndIdempotencyKey("PHARMACY_SENTINEL", key)`. Si ligne existante : comparer `payload_hash` → identique = réponse stockée avec `idempotent=true` ; différent = 409 `CONFLIT_IDEMPOTENCE`. Si concurrence (`DataIntegrityViolationException` à l'insert) : relecture + même comparaison.
3. **Persistance initiale** (transaction courte) : insert `statut_fse = RECUE`, `mode`, `correlation_id`, `payload_hash`. Ainsi `RECUE` et `REJETEE` restent observables même en cas d'échec ultérieur.
4. **Vérification INS** via `IdentityInsClient` → endpoint minimal `eligibility` si Q16 validé, sinon `GET /api/v1/ins/{ins}` ; bearer propagé, timeouts 2 s / 3 s, pas de retry ici. Mapping complet des codes amont (§4.3). Échec → mise à jour `REJETEE` + `error_code`, puis exception mappée.
5. **Prescription** via `PrescriptionVerificationPort` (Q4/Q18). Rejet → `REJETEE` + 422.
6. **Consentement** (optionnel, Q17) via `ConsentCheckPort`, fail-closed si activé → `REJETEE` + 422.
7. **Fraude** (optionnel, Q13) via `FraudCheckPort` ; `REJETE` bloquant en prod → `REJETEE`, pas de liquidation. Mapping des champs du fixture à cadrer.
8. **Liquidation** via `LiquidationPort.liquidate(LiquidationCommand)` avec `ins`, `statutAld`, `organismeAmo`, `code_produit`, `quantite`, `montant_facture`, `date_dispensation` (le calcul TNR/NGAP appartient au Membre 6). En mode stub, aucun montant n'est calculé : `statut_fse = RECUE`, `statut_liquidation = EN_ATTENTE_LIQUIDATION`, montants null, `mode = STUB`, aucun événement.
9. **Finalisation** (transaction courte) : update `statut_fse = VALIDEE`, `statut_liquidation` selon l'enum UI, montants, `liquidation_id`, `updated_at` ; appel à `FseValidatedEventPublisher.publish(...)`, dont l'adapter Membre 4 écrit l'outbox dans **la même transaction locale** si Q10 le confirme.
10. **Réponse 200** avec `idempotent`, `mode`, `correlation_id`. Aucun `Location`.

Gestion des échecs : chaque étape 4–7 met à jour la FSE en `REJETEE` dans sa propre transaction courte avant de lever l'`ApiException` ; `GlobalExceptionHandler` renvoie `ErrorResponse` sans PII ni détail d'exception.

---

## 7. Architecture de code

### 7.1 `ms-identite-ins` — ajouts (aucun fichier d'un autre membre touché)

```
com.g1.msidentiteins
├── config/IdentityMatchProperties.java   (NOUVEAU, @ConfigurationProperties("identity.match"))
├── match/                                 (NOUVEAU)
│   ├── IdentityMatchService.java
│   ├── NameNormalizer.java
│   ├── Similarity.java
│   └── MatchDecision.java                 (record interne : statut, score, patient, candidats, code erreur)
├── repository/
│   ├── PatientRepository.java             (MODIFIÉ : findAllByCnie, findByCnie exact,
│   │                                       findByIdForUpdate @Lock, findCandidates)
│   └── LocalIdentifierRepository.java     (existant, utilisé pour save + lookup)
├── web/
│   ├── MatchController.java               (NOUVEAU, POST /api/v1/ins/match)
│   ├── PatientController.java             (MODIFIÉ : retrait de matchPatient, GET enrichi,
│   │                                       /by-cnie ambigu, 404 JSON)
│   └── dto/
│       ├── MatchRequest.java              (NOUVEAU, record + Bean Validation)
│       ├── MatchCandidateDto.java         (NOUVEAU)
│       ├── MatchAmbiguityResponse.java    (NOUVEAU, 422)
│       └── PatientCardResponse.java       (MODIFIÉ : + match_score)
└── security/CorrelationIdFilter, Consent*, IdentityLifecycle*, Dgsn* : INTACT
```
`GlobalExceptionHandler` existant couvre déjà `ApiException` ; aucun changement sauf ajout d'un handler pour `MatchAmbiguityResponse` si nécessaire.

### 7.2 `ms-facturation-amo` — création complète (socle partagé à valider Q19)

```
ms-facturation-amo/
├── pom.xml                       (Boot 3.5.16, Java 21, Cloud 2025.0.3)
├── mvnw, mvnw.cmd, .mvn/wrapper/maven-wrapper.properties  (cohérents avec ms-identite-ins)
├── docker-compose.yml            (PostgreSQL local, DB facturation_amo)
├── README.md                     (EXISTANT — compléter les endpoints)
└── src/main/
    ├── java/com/g1/msfacturationamo/
    │   ├── MsFacturationAmoApplication.java
    │   ├── config/
    │   │   ├── SecurityConfig.java        (Resource Server JWT, matcher par route,
    │   │   │                               roles claim -> ROLE_*, X-Actor-* ignorés)
    │   │   ├── CorrelationIdFilter.java
    │   │   ├── HttpClientConfig.java      (RestClient + timeouts + propagation Bearer)
    │   │   └── StubConfiguration.java     (@Profile dev/test + @ConditionalOnProperty
    │   │                                   app.stubs.enabled, @Bean + @ConditionalOnMissingBean)
    │   ├── entity/FsePharmacy.java
    │   ├── repository/FsePharmacyRepository.java
    │   ├── service/
    │   │   ├── PostFsePharmacyService.java
    │   │   ├── FsePharmacyMapper.java
    │   │   └── ExceptionCodes.java
    │   ├── integration/                   (PORTS + STUBS)
    │   │   ├── IdentityInsClient.java / HttpIdentityInsClient.java
    │   │   ├── PrescriptionVerificationPort.java + stub
    │   │   ├── ConsentCheckPort.java + stub (Q17)
    │   │   ├── LiquidationPort.java + stub sûr (Q9)
    │   │   ├── FraudCheckPort.java + stub (Q13)
    │   │   └── FseValidatedEventPublisher.java + NoOp stub (Q10)
    │   ├── web/
    │   │   ├── PharmacyFseController.java
    │   │   ├── HealthController.java
    │   │   ├── ApiException.java
    │   │   ├── GlobalExceptionHandler.java
    │   │   └── dto/ (PharmacyDispensationRequest, PharmacyFseResponse, InsEligibility,
    │   │              PrescriptionVerification, LiquidationCommand, LiquidationResult,
    │   │              FraudDecision, FseValidatedEvent, ErrorResponse)
    └── resources/
        ├── application.yml       (8002, Eureka, datasource PG, Flyway, issuer/audience)
        ├── application-dev.yml   (app.stubs.enabled=true)
        └── db/migration/V1__fse_pharmacy_schema.sql
```

Dépendances explicites du `pom.xml` : `starter-web`, `starter-security`, `starter-oauth2-resource-server`, `starter-data-jpa`, `starter-validation`, `starter-actuator`, `spring-cloud-starter-netflix-eureka-client`, `flyway-core`, `flyway-database-postgresql`, `org.postgresql:postgresql` (runtime) ; test : `starter-test`, `spring-security-test`, `spring-boot-testcontainers`, `org.testcontainers:postgresql`, `junit-jupiter`.

Conventions : records pour les DTO, entités POJO avec getters/setters explicites, injection par constructeur, `snake_case` via `@JsonProperty`, pas de Lombok/MapStruct, `ApiException(HttpStatus, code, message)` + `GlobalExceptionHandler`.

---

## 8. Sécurité & conformité

- **JWT** : le gateway valide le token ; chaque service revalide localement (`issuer = IDENTITY_ISSUER`, `audience = platform-api`, JWKS `${IDENTITY_JWK_SET_URI:http://localhost:8001/oauth2/jwks}`). Le bearer est propagé tel quel ; aucun `X-Actor-*` n'est accepté comme preuve. Le nouveau service réplique le convertisseur `roles → ROLE_*` de `ActorJwtAuthenticationConverter`.
- **Rôles** : `/fse/pharmacy` → `hasAnyRole("PHARMACIEN", "AGENT_AMO")` (Q11) ; les matchers sont spécifiques par route pour ne pas bloquer `/fse/consultation` du Membre 1. `/match` et `GET /ins/{ins}` restent « authentifié » tant que Q16 n'est pas tranchée ; le durcissement (ou l'endpoint `eligibility`) est à décider avec le propriétaire de `ResourceServerConfig`.
- **Validation** : `@Valid` + `@NotBlank`, `@Pattern`, `@NotNull`, `@Positive`, `@Size` ; `HttpMessageNotReadableException` → 400 sans écho du payload.
- **Logs / Loi 09-08** : jamais de nom, prénom, CNIE, IPP, **ni d'INS** dans les logs (un INS haché reste réversible par dictionnaire) ; uniquement `correlation_id`, codes d'erreur, durées et statuts. Messages d'erreur génériques (`INS_INCONNU`, pas « l'INS X... »). Le test de capture de logs couvre aussi les logs DEBUG des clients HTTP. Les données d'acte stockées (`code_produit`, quantité, montant, INS) sont des données de santé : base légale, contrôle d'accès et durée de rétention à confirmer (Q17).
- **Corrélation** : canonique unique `X-Correlation-ID` (Q12) ; filtre `OncePerRequestFilter @Order(HIGHEST_PRECEDENCE)` dans les deux services, MDC + réponse + propagation dans l'appel HTTP et le port d'événement. Le gateway transmet l'en-tête mais ne le génère pas ; sans ajout CORS (Q20), la corrélation navigateur reste par saut.
- **Stubs** : `@Bean` dans `StubConfiguration` (`@Profile({"dev","test"})` **et** `@ConditionalOnProperty(name="app.stubs.enabled", havingValue="true")`, `@ConditionalOnMissingBean<Port>`), actifs uniquement avec `application-dev.yml`. En mode stub : aucun montant calculé, aucun événement `fse.validee`, `mode = "STUB"` dans la réponse. En prod, les ports `LiquidationPort`, `PrescriptionVerificationPort`, `FraudCheckPort`, `FseValidatedEventPublisher` sont requis : démarrage en échec explicite si absents (test de non-régression prévu).
- **Secrets** : aucun mot de passe en dur ; `DB_*` et `IDENTITY_*` via variables d'environnement ; keystore de dev inchangé.

---

## 9. Stratégie de tests

| Niveau | Service | Fichiers prévus | Contenu |
|---|---|---|---|
| Unitaire | identité | `match/IdentityMatchServiceTest`, `NameNormalizerTest`, `SimilarityTest` | INS exact, CNIE unique/dupliqué, IPP exact/conflit (409), translittérations (`AL AMI`, `BIN ALI`, `IDRISSY`), veto sexe/CNIE, redistribution des poids, frontières 0.70/0.92 et écart 0.05, `AMBIGU`, INS fusionné + cycle, `CERTAIN` sans attachement probabiliste, IPP persistant via `save`. |
| Unitaire | facturation | `service/PostFsePharmacyServiceTest` (Mockito) | validation, idempotence (hash identique → 200 / différent → 409), 404/502/504 identité, `DROITS_FERMES`, prescription rejetée, consent refusé, fraude `REJETE`, liquidation indisponible, propagation `correlation_id`, capture de logs (aucun PII), mode stub sans montant ni événement. |
| Contrôleur | identité | `web/MatchControllerTest` (MockMvc) + test HTTP réel | 200/400/404/409/422, corps `ErrorResponse`/`MatchAmbiguityResponse`, `X-Correlation-ID`, JWT avec/sans rôles. |
| Contrôleur | facturation | `web/PharmacyFseControllerTest` (`@WebMvcTest` + security mock) | 200/400/401/403/422/503, validation Bean, `snake_case`, convertisseur `roles`. |
| Intégration | identité | `MatchApiIntegrationTest` (reprend `support/TestDatabase` : MySQL Testcontainers ou `IT_DB_*`) | V4 appliquée, seed 3 patients + doublon CNIE, `/match` et `/ins/{ins}` réels, `/by-cnie` ambigu → 409 (plus de 500). |
| Intégration | facturation | `FsePharmacyIntegrationTest` + `support/TestPostgres.java` (Testcontainers PostgreSQL, `@EnabledIf` + `IT_DB_*`) | Flyway V1, insert réel, rejeu idempotent, unicité `(source_system, idempotency_key)`, concurrence, statuts `RECUE/REJETEE/VALIDEE` observables. |
| Contrat | transversal | `doc/payloads/g1-ms-facturation-amo-pharmacy.json` (Q14) | Exemples requête/réponse alignés §4.3. |
| Non-régression | facturation | `StubSafetyTest` | Profil `prod` sans port réel → échec de démarrage explicite ; aucun `fse.validee` émis en mode stub. |

Jeux de données (dérivés du seed, sans le modifier ; **isolation/reset obligatoire** car `Lot3EndpointsIntegrationTest` mute le statut de T2) :
- `T1` : `INS-MA-2026-88492014`, CNIE `AB123456`, `ALAMI Youssef`, 1988-04-12, M, CNSS, droits=true, ALD=false, IPP `CHU_RABAT/IPP-104` + `CHU_CASA/IPP-872`.
- `T2` : doublon intentionnel `INS-MA-2026-88492099`, même CNIE, `PROVISOIRE` (remis à `PROVISOIRE` en `@BeforeEach`).
- `T3` : `INS-MA-2026-77120345`, `BENALI Salma`, 1992-09-23, F, CNOPS, ALD=true, IPP `CHU_FES/IPP-512` (test pharmacie, taux 100 % à confirmer avec le Membre 6).
- Bruit `AL AMI` / `Yussef` / 1988-04-13 → score calculé **≈ 0.852** (`0.35×0.85 + 0.25×0.857 + 0.30×0.8 + 0.10`) ⇒ `MATCH_POSSIBLE` ; à assérer par une plage, pas par « ~0.9 ».

Commandes finales :
```powershell
./mvnw.cmd -f ms-identite-ins clean verify
./mvnw.cmd -f ms-facturation-amo clean verify
```
`@EnabledIf` peut rendre `verify` vert avec zéro test d'intégration si Docker/DB manquent : la sortie doit l'indiquer explicitement et les scénarios critiques rester couverts en unitaire.

---

## 10. Dépendances avec les autres membres et stubs prévus

| Membre / élément | Dépendance | Ce que je fais | Ce que je **ne** fais **pas** |
|---|---|---|---|
| Membre 1 (gateway, compose racine, Keycloak, `/fse/consultation`) | Route `/api/v1/fse/**` déjà présente ; Eureka ; CORS | Service enregistré sous `ms-facturation-amo`, port 8002 ; `docker-compose.yml` **local au module** ; `SecurityConfig` par route ; demande Q20 (header CORS) et Q16 (JWT UI) | Modifier `api-gateway/`, le compose racine, `.env.example`, `/fse/consultation` |
| Membre 3 (DGSN mock, `/ins/merge`, consent, UI) | `dgsn_citizen` (seed), fusions | Utilise la cohérence CNIE au niveau matching (Q21) ; laisse les fusions au Membre 3 | Modifier `ConsentService`, `IdentityLifecycleService`, `Dgsn*`, `ConsentController`, `ResourceServerConfig`, `g1-portal-ui` |
| Membre 4 (outbox Kafka `fse.validee`, consumer, Resilience4j, seeds) | Publication d'événement, retry/circuit-breaker, seeds | Port `FseValidatedEventPublisher` + NoOp ; aucun Spring Kafka / Resilience4j / table d'outbox / seed | Toucher à leurs fichiers ou topics |
| Membre 5/6/7 (fraude, liquidation TNR/NGAP, UI) | Calcul de liquidation, score fraude, éventuelle UI | Ports `LiquidationPort`, `FraudCheckPort` + stubs sûrs ; `statut_liquidation` aligné sur l'enum UI | Implémenter TNR/NGAP, appeler `ms-ia-fraude` en réel, modifier l'UI |
| Pharmacy Sentinel (G2) | Format des dispensations | Contrat proposé §4.3 + mapping isolé + stub de test | Modifier `ms-pharmacy-sentinel/README.md` ou figer un contrat sans accord |

Règle des stubs : package `integration`, `@Bean` dans `StubConfiguration`, profils `dev/test` **et** propriété `app.stubs.enabled=true`, `@ConditionalOnMissingBean<Port>`. Jamais activés en prod.

---

## 11. Découpage en tâches ordonnées

| # | Tâche | Critère d'acceptation | Effort |
|---|---|---|---|
| 0 | Obtenir Q1–Q21 (bloquant) | Plan mis à jour, hypothèses remplacées | **bloquant, non estimé** |
| 1 | `V4__lot2_matching_indexes.sql` + méthodes repository | `clean verify` identité vert ; `ddl-auto: validate` OK ; `@Lock` et `findCandidates` testés | 0,5 j |
| 2 | `config/IdentityMatchProperties`, `NameNormalizer`, `Similarity` | Tests unitaires verts (translittérations, Levenshtein, veto, bornes) | 1 j |
| 3 | `IdentityMatchService` (déterministe ordonné + scoring + conflits + verrou) | 409 IPP sur tous les chemins, aucune écriture sur states non déterministes | 1,5 j |
| 4 | `MatchController` + DTO + retrait ancienne méthode + GET enrichi + `/by-cnie` ambigu | Contrat §4.1/§4.2 respecté ; 404 JSON ; corps plat conservé | 1 j |
| 5 | Intégration identité (MySQL Testcontainers) | `MatchApiIntegrationTest` vert ; doublon CNIE sans 500 ; corrélation vérifiée | 1 j |
| 6 | Bootstrap `ms-facturation-amo` (pom + wrapper + app + config + security + corrélation + health + Flyway V1) | `/health` 200, Flyway appliqué, Eureka `UP`, JWT requis, `/fse/consultation` non cassé | 1,25 j |
| 7 | Entité/repository + ports & stubs sûrs (incl. `ConsentCheckPort`) | Stubs uniquement `dev/test` + propriété ; test `StubSafetyTest` vert | 1 j |
| 8 | `PostFsePharmacyService` + contrôleur + error handler | Flux §6 testé, idempotence/conflits/REJETEE/mode STUB couverts | 1,5 j |
| 9 | Intégration facturation (PostgreSQL Testcontainers) | Rejeu idempotent, contrainte unique, statuts observables | 1 j |
| 10 | Contrat JSON `g1-...-pharmacy.json` + README + vérification finale | `clean verify` vert sur les deux modules ; `git diff` limité aux dossiers autorisés | 0,5 j |

**Total hors clarifications : ~10,75 jours-homme.** Les tâches 6–10 dépendent de Q3/Q4/Q9/Q10/Q13/Q16/Q17/Q19.

---

## 12. Risques et plan de repli

| Risque | Probabilité / impact | Plan de repli |
|---|---|---|
| PostgreSQL imposé pour l'identité (Q1) | Moyenne / fort | Rester MySQL ; si refus, geler LOT 2 identité et demander une migration coordonnée V1–V3 avant tout code. |
| Contrat Pharmacy Sentinel différent (Q3) | Forte / moyen | Mapping isolé dans `PharmacyDispensationRequest` ; aucune règle métier ne dépend des noms de champs. |
| Ports Membre 6/4 non livrés (Q9/Q10) | Moyenne / moyen | Stubs sûrs en dev/test ; prod en échec explicite plutôt que montants approximatifs. |
| Faux positifs sur CNIE dupliqué | Réelle / fort | Désambiguïsation explicite + `AMBIGU` 422 + aucune écriture ; revue humaine par le Membre 3. |
| Rupture UI sur `/match` / absence de JWT (Q7/Q16) | Certaine / moyen | Format plat conservé ; mitigation : correction UI/JWT par le Membre 7/1, hors de ce lot. |
| Corrélation non bout-en-bout (Q20) | Certaine / faible | Génération locale, header canonique unique, propagation serveur-à-serveur ; demande CORS au Membre 1. |
| RBAC trop large sur `/match` (Q16) | Réelle / fort | Endpoint `eligibility` minimal proposé ; sinon décision explicite avant implémentation. |
| Appel identité indisponible | Moyenne / moyen | Timeouts 2 s / 3 s, 502/504 explicites, aucun retry ici (Membre 4), aucun fallback qui invente un INS ou des droits. |
| Docker indisponible | Moyenne / faible | `IT_DB_*` ou tests désactivés via `@EnabledIf` ; scénarios critiques couverts en unitaire. |
| Conflits de socle sur `ms-facturation-amo` (Q19) | Moyenne / moyen | Matchers par route, colonnes nullable, `liquidation_id`, aucun fichier d'un autre membre touché. |
| PII dans les logs | Faible / fort | Aucun INS loggé (même haché), capture de logs en test, messages génériques. |

---

**Arrêt :** ce plan doit être validé par un `GO` explicite (éventuellement accompagné de corrections aux questions Q1–Q21) avant toute création ou modification de fichier supplémentaire.
