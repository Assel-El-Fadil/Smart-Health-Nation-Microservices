# ms-certification-dm-ia

| Information | Valeur |
| :--- | :--- |
| Service Name | `ms-certification-dm-ia` |
| Groupe | G4 — Gouvernance IA, Cybersécurité & DPI |
| Rôle fonctionnel | Instruction des dossiers DM-IA, évaluation sur jeux de test scellés et registre public des IA certifiées. |
| IP Proxmox | `192.168.1.14` |
| Port | `8010` (local dev via Docker Compose: `8082`) |
| Route API Gateway | `/api/v1/certification/**` |
| OpenAPI / Swagger UI | `/swagger-ui.html` · `/v3/api-docs` |

---

## 1. Quick start (local development)

From `ms-certification-dm-ia/`:

```bash
docker compose up --build
```

This starts:
- **`certification-dm-ia-postgres`** (PostgreSQL 16 on `localhost:5432`, db `certification_dm_ia`, user `certification_dm_ia_app`)
- **`certification-dm-ia-minio`** (MinIO API on `localhost:9000`, console on `http://localhost:9001`, credentials `minio` / `change-me-too`)
- **`ai-grc-stub`** (WireMock S1 stub on `http://localhost:8081`, mappings in `wiremock/mappings/s1.json`)
- **`certification-dm-ia-service`** (Spring Boot on `http://localhost:8082`, `SPRING_PROFILES_ACTIVE=dev`)

Verify the service is ready:

```bash
curl http://localhost:8082/actuator/health/readiness
```

### Running tests without Docker

Unit and `@WebMvcTest` slice tests (no DB/MinIO required):

```bash
mvn test "-Dtest=!MsCertificationDmIaApplicationTests"
```

> `MsCertificationDmIaApplicationTests.contextLoads()` requires running PostgreSQL and MinIO instances configured via environment variables.

---

## 2. Environment variables

| Variable | Description | Dev Compose value |
| :--- | :--- | :--- |
| `DB_URL` | PostgreSQL JDBC URL | `jdbc:postgresql://certification-dm-ia-postgres:5432/certification_dm_ia` |
| `DB_USER` | PostgreSQL user | `certification_dm_ia_app` |
| `DB_PASSWORD` | PostgreSQL password | `change-me` |
| `MINIO_ENDPOINT` | MinIO S3 endpoint | `http://certification-dm-ia-minio:9000` |
| `MINIO_ACCESS_KEY` | MinIO access key | `minio` |
| `MINIO_SECRET_KEY` | MinIO secret key | `change-me-too` |
| `S1_BASE_URL` | S1 base URL (`M1` reads) | `http://ai-grc-stub:8080` |
| `JWKS_URI` | Groupe D JWKS URI | `http://localhost:8080/dev/jwks.json` |
| `JWT_ISSUER` | Expected JWT `iss` (optional; empty skips check) | _(empty)_ |
| `MAX_UPLOAD_MB` | Max file upload size in MB | `50` |
| `COMPLEMENT_DEADLINE_DAYS` | Days before a complement request expires | `15` |
| `COMPLEMENT_MAX_ROUNDS` | Maximum complement rounds per dossier | `3` |

### Dev-profile helpers (`SPRING_PROFILES_ACTIVE=dev` only)

Never enable the `dev` profile on Proxmox. When active:
- `GET /dev/jwks.json` — serves the dev RSA public key (regenerated on every restart).
- `GET /dev/token?uid=u-1042&roles=CHERCHEUR` — mints an RS256 JWT (`roles` is comma-separated, e.g. `CHERCHEUR`, `AGENT_AGENCE`, `MEMBRE_COMITE_CERT`, `ANALYSTE_CERT`).
- `GET /dev/s1-check/{aiId}` — forwards `Authorization: Bearer ...` to S1 (`M1`).

### WireMock S1 fixtures (`wiremock/mappings/s1.json`)

| `aiId` | `status` | `riskClass` | `ownerUid` | Use case |
| :--- | :--- | :--- | :--- | :--- |
| `ai-7f3a21` | `REGISTERED` | `HIGH` | `u-1042` | Happy path (requires `TECHNICAL_DOC`, `INTERNAL_TEST_RESULTS`, `SECURITY_AUDIT`) |
| `ai-low01` | `REGISTERED` | `LOW` | `u-1042` | Low-risk happy path (requires `TECHNICAL_DOC`, `INTERNAL_TEST_RESULTS`) |
| `ai-other01` | `REGISTERED` | `MEDIUM` | `u-2000` | Ownership check (`403 FORBIDDEN` for `u-1042`) |
| `ai-draft01` | `SUBMITTED` | `null` | `u-1042` | Gate check (`422 AI_NOT_REGISTERED`) |
| `ai-down` | `503` | — | — | Retry + `503 S1_UNAVAILABLE` |
| `ai-slow` | `200` (5s delay) | `LOW` | `u-1042` | Timeout (3s) + retry + `503 S1_UNAVAILABLE` |

---

## 3. Working conventions for Person 2

- **Flyway migrations:** `V1__init.sql` already creates all 9 tables, indexes, and append-only triggers. Start any new migration at **`V10__...`** and never edit `V1__init.sql`.
- **Error envelope:** throw `ApiException(HttpStatus, code, message)` (or domain subclasses like `DossierStateException`); `GlobalExceptionHandler` wraps all errors into `{ timestamp, status, error, code, message, path, correlationId }`.
- **Audit journal:** every state transition or sensitive action must call `AuditService.record(...)` (or `recordSystem(...)` in background jobs) inside the `@Transactional` business boundary (`Propagation.MANDATORY`).
- **Role mapping:** `RoleMapper` maps Groupe D's confirmed JWT role strings (`CHERCHEUR`, `AGENT_AGENCE`, `MEMBRE_COMITE_CERT`, `ANALYSTE_CERT` via `s2.roles.*`) onto internal authorities (`CHERCHEUR`, `AGENT_AGENCE`, `MEMBRE_COMITE`, `ANALYSTE_CERT`) used in `@PreAuthorize`.
- **Object-level hiding:** non-owners reading/modifying another researcher's dossier receive `404 NOT_FOUND` (`CurrentUser.requireOwner` / `requireOwnerOrStaff`), not `403`.
- **Sealed test sets:** never stream or expose `storageKey` from `Bucket.TEST_SETS` in any controller or DTO.

---

## 4. API collections (Step 1.11)

Two runnable collections are provided under `http/`:
- **IntelliJ / VS Code REST Client:** [`http/s2-handover.http`](http/s2-handover.http) — full end-to-end flow using inline sample payloads (works immediately against `docker compose up`).
- **Postman Collection v2.1:** [`http/s2-handover.postman_collection.json`](http/s2-handover.postman_collection.json) — import into Postman along with the tiny valid sample files in `http/samples/`.

---

## 5. Handover status

### Done (Steps 1.1 – 1.10)
- **1.1** Project skeleton, Docker Compose (PostgreSQL 16, MinIO, WireMock S1 stub), Actuator health/readiness/Prometheus, `CorrelationIdFilter`, `GlobalExceptionHandler`, OpenAPI (`springdoc`).
- **1.2** Flyway `V1__init.sql` (all 9 tables, partial unique indexes, append-only triggers on `audit_event` & `decision`).
- **1.3** JWT RS256 resource server (`SecurityConfig`), `RoleMapper`, `CurrentUser` (404 hiding), `BearerTokens`, `JsonSecurityErrorHandler`, and `dev`-only token/JWKS endpoints.
- **1.4** Append-only `AuditService` (`Propagation.MANDATORY`, optional SHA-256 hash chain).
- **1.5** MinIO `StorageService` (`s2-dossier-documents`, `s2-sealed-test-sets`), SHA-256 calculation on upload and `openVerified` before streaming.
- **1.6** `S1Client` (`GET /api/v1/ai-grc/ai-systems/{aiId}` with bearer & correlation forwarding, 3s timeout, 1 retry → `503 S1_UNAVAILABLE`) + WireMock stub.
- **1.7** `CertificationDossier`, `DossierStatus` state machine, `DossierCompleteness`, `DossierService`, `DossierController` (`open`, `mine`, `list`, `detail`, `submit`, `withdraw`).
- **1.8** `DossierDocument`, `DocumentService`, `UploadPolicy` (PDF/DOCX/CSV/ZIP/JSON, 50 MB limit, header sniffing), `DocumentController` (`upload`, `list`, `download`, `delete`).
- **1.9** Review flow: `ComplementRequest`, `ComplementProperties` (`15` days, max `3` rounds), `POST /dossiers/{id}/claim` (with M1 re-read & snapshot refresh), `POST /dossiers/{id}/complements`, optional answer `message` on `POST /dossiers/{id}/submit`, `POST /dossiers/{id}/accept` (`UNDER_REVIEW → IN_EVALUATION`), and documents + complement requests in `GET /dossiers/{id}`.
- **1.10** Sealed test sets: `TestSet`, `TestSetService`, `TestSetController` (`GET /test-sets`, `POST /test-sets`, `POST /test-sets/{id}/retire`), dataset-only upload validation (`CSV`, `ZIP`, `JSON`), metadata-only responses (no content endpoint, no `storageKey`).

### Remaining (Person 2 — §13.3)
- **2.1** Manual evaluation (Option A): `Evaluation` entity/service/controller, `thresholds.yml`, JSON report generation, dossier `IN_EVALUATION → EVALUATED`.
- **2.2** Decision & Public Registry: `Decision`, `RegistryEntry`, `POST /dossiers/{id}/decision`, `GET /dossiers/{id}/decisions`, `GET /public/registry`, `GET /public/registry/{aiId}`.
- **2.3** Suspension (`M2`): `SuspensionCase`, idempotent `POST /internal/incidents`, `GET /suspension-cases`, `GET /suspension-cases/{id}`, `POST /suspension-cases/{id}/resolution`.
- **2.4** Scheduled Jobs & Manual Re-certification: `RecertificationJob`, `ComplementExpiryJob`, `POST /registry/{aiId}/recertification`.
- **2.5** Automated evaluation (Option B): `PUT /dossiers/{id}/prediction-endpoint`, `EvaluationRunner`, `PredictionClient` with SSRF guards, batching, metrics/bias/robustness, retry.
- **2.6** Indicators (`GET /indicators`) + Supervision Hub endpoint (`GET /api/v1/certification/stats`, wrapping `IndicatorService` into Groupe A's `{ source: "certification", genere_le, elements }` envelope, authorized via `SCOPE_stats.read` in `SecurityConfig` — see `doc/supervision-s2-certification.md` and `doc/payloads/g4-ms-certification-dm-ia-stats.json`).
- **2.7** Security & validation hardening against spec §10.
- **2.8** UI screens (spec §12), coordinated with S1 portal owners.

### Known caveats / open points
1. **`MsCertificationDmIaApplicationTests`:** `contextLoads()` has no Testcontainers setup in `pom.xml` yet and fails if run without PostgreSQL and MinIO reachable; use `mvn test "-Dtest=!MsCertificationDmIaApplicationTests"` for offline test runs.
2. **Evaluation/Job config not added yet:** `thresholds.yml` and `s2.evaluation.*` / `s2.recertification.*` properties (spec Appendix B.1–B.2) are left for steps 2.1, 2.4, and 2.5.
3. **Groupe D alignment:** Role strings (`CHERCHEUR`, `AGENT_AGENCE`, `MEMBRE_COMITE_CERT`, `ANALYSTE_CERT`) and `uid` string claim are aligned with `ms-identite-ins`. `JWT_ISSUER` (`s2.security.issuer`) still defaults to empty (issuer validation disabled) until Groupe D confirms the `iss` value.
4. **Upload sniffing:** `UploadPolicy` verifies file headers (`%PDF-`, `PK\x03\x04`, JSON `{`/`[`, NUL-free CSV) against the filename extension; dummy empty or plain-text `.pdf` files will be rejected with `415 FILE_TYPE_NOT_ALLOWED`.
5. **Dev auth key rotation:** `DevAuthController` generates a new RSA keypair on each container restart, so previously minted dev tokens return `401` after a restart.
