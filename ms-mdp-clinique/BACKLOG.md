# Backlog

Items noted for later (`implementation-plan.md` §11, rule 6).

## Current status (2026-12-10)

**Built:** Phases 1 to 4 of `implementation-plan.md`. **Not done:** Phase 5, the scenarios against the deployment.

**Last checked locally (2026-12-10):** 318 Java tests, 13 portal tests, and the Topic B end-to-end run (`verify/README.md`, mode F). No run yet with G5's discharge service itself.

**Waiting on others**

| Group | What is left |
|---|---|
| G5 | Turn the publisher on (`DISCHARGE_KAFKA_ENABLED`) and run it against us; listen to our answer, if they want to know about a `FAILED` |
| G2 | Fix the prescriptions URL, produce dispensations on Topic C, agree the topic name |
| G1 | SMTP on the server, so patients receive their login code |
| S3 | Merge and run their fix for our `next` link |
| Fraud service (`ms-ia-fraude`) | Fix the address it calls us at, and agree how it is allowed to read (below) |

**To do on the deployment:** create the topics (Topic A; Topics B and C with their `.dlq`; `g4.discharge.sync-ack`), log into the portal with a real patient whose INS we hold, and run the alerts and S3's audit read through the live gateway.

**To do before replying to G1:** test the portal login from their space selector (below, Portal sign-in).

**Open points on our side** (details in the sections below)
- **To fix, decided (2026-12-10):** create a real active prescription for each medicine of G5's discharge prescription. Today it is only text in the visit report, so a pharmacy does not see it.
- **To fix, deferred (2026-12-10):** a discharge can undo a change made between the doctor's validation and the patient's departure.
- Not viewed in a browser yet: the portal's multi-line report sections.

## Read access for other services

**Closed 2026-12-07.** Settled by G1's token contract (shared in the GC) and confirmed against the code. When a user is behind the call, G5/G2 forward that user's token and the matrix already governs it: G5 Exchange does this today (`setBearerAuth(user.accessToken())`), and `MEDECIN` / `RECEPTIONNISTE` / `PHARMACIEN` are enforced for reads and writes; dossier updates (Topic B) and dispensations (Topic C) reach us over Kafka, which carries no token. A service client is only for a call with **no user behind it** over HTTP — `client_credentials`, `sub=client_id`, no `roles`/`uid`, scopes only (the shape of the existing `ms-macert-soc` and `stats.read` branches). G1 has minted none for G5/G2 against S4 and none is requested. Messages sent to G5 and G2: forward the user token (`MEDECIN`/`RECEPTIONNISTE` for G5, `PHARMACIEN` for G2), else ask G1 for a service client + scope. **Reopen only if a group comes back needing a no-user HTTP call** — then G1 defines the scope and we add a `SCOPE_*` branch here and in `PermissionMatrix` (the comment there marks the spot).

## Patient `ins` claim

**Closed 2026-12-07.** The merged `ms-identite-ins` `AccessTokenCustomizer` emits `ins` for PATIENT accounts. G1 now creates those accounts (`/api/v1/ins/comptes/patients`, from an existing INS), so PATIENT tokens exist. **Tried with a real one 2026-12-08**: own `$everything` and file download, consent on and off, and a refusal on another dossier.

## Research consent endpoint

**Built 2026-12-08** (`conventions.md` §5): `PUT /fhir/v1/mdp/patient/{ins}/research-consent`. The toggle only stores the value: nothing goes on Topic A until the patient's next dossier change.

**Read route built 2026-12-09**: `GET` on the same path returns the stored value. **Closed 2026-12-09**: `ConsentPage` calls it on load and keeps the toggle disabled until the value arrives.

## Portal sign-in

**Built 2026-12-09** (`portal/src/auth/`): OIDC with G1, authorization code + PKCE, public client `mdp-portal`; hand-written because plain http on the LAN has no `crypto.subtle`. **Rehearsed locally 2026-12-09** against G1's own `ms-identite-ins` and `api-gateway` over plain http, with `mdp-portal` registered through environment settings: login, token claims, file download, consent, two silent renewals, reload and logout all worked. `docker-compose.yml` passes `VITE_OIDC_AUTHORITY`, `VITE_OIDC_CLIENT_ID` and `VITE_OIDC_SCOPE` to the `mdp-portal` image build; all are empty by default, so OIDC stays off unless set.

**G1 registered `mdp-portal` 2026-12-10** (message, and now in the class repo `main` at `4656d02`: `MDP_PORTAL_*` in `ms-identite-ins/.env.example`, `application.yml` and `application-dev.yml`, plus origin `http://172.16.1.224:5174` added to the gateway's `CORS_ALLOWED_ORIGINS`). Contract G1 gave: public client, authorization code + PKCE S256, no secret, scopes `openid profile`; redirect URIs `http://localhost:5174/auth/callback` and `http://172.16.1.224:5174/auth/callback`; post-logout `http://localhost:5174/` and `http://172.16.1.224:5174/`; CORS allows both origins; access token 15 min, refresh token 8 h rotated at each use (old one refused, keep the latest). Issuer is `http://localhost:8080` locally and `http://172.16.1.242:8080` on the server — build the image with that as `VITE_OIDC_AUTHORITY` (and give `ms-mdp-clinique` the same `IDENTITY_ISSUER`). Two notes from G1: URLs must match exactly (port, path, and the trailing `/` on logout), and `/connect/logout` needs the **latest** `id_token` in `id_token_hint` or it answers 400 — our `oidc.ts` already keeps the newest `id_token` each refresh and sends addresses built from the browser's origin, so run the portal on `localhost:5174` or `172.16.1.224:5174` (not `127.0.0.1`). Left: G1 sets SMTP on the server so patients receive the code, and the end-to-end login is tested on the deployment with a real patient whose INS also exists in our database.

**G1's space selector links to us (message and `main` `f5d87c1`, 2026-12-10):** a `PATIENT` gets a plain link to `http://172.16.1.224:5174/`, with no token passed. Nothing to change here: `main.tsx` already starts the login when the portal opens without a session, provided the image was built with `VITE_OIDC_AUTHORITY`. `MEDECIN` should keep going to G5: our portal only shows the signed-in patient's own dossier.

**To do before answering G1 (decided 2026-12-10): test the login from their selector, then reply.** G1 asks us to confirm our frontend's address and roles. Test: build the portal with `VITE_OIDC_AUTHORITY`, sign in on the selector as a patient whose INS is in our database, click « Mon dossier médical », and check that the dossier opens in the new tab without asking for the CIN or the code again. Reply to send once it passes:

> Bonjour,
> Pour mdp-portal (G4, dossier médical) :
> 1. Adresse : http://172.16.1.224:5174/ (retour de connexion : `/auth/callback`).
> 2. PATIENT → mdp-portal : c'est correct. La connexion se lance automatiquement à l'ouverture.
>
> MEDECIN : à laisser vers G5. Notre portail n'affiche que le dossier du patient connecté.
> DECLARANT_HOPITAL et MEMBRE_COMITE_CERT concernent d'autres services G4, qui vous répondront.

## Deployment MinIO image

The local stack uses `cgr.dev/chainguard/minio`, pinned by digest. Signature verification is out of scope (decided 2026-12-07); the deployment image is the deployment's own choice.

## Seed data

**Closed 2026-12-07**: not a bug. The seed file writes the doctor of `cons-042` as `INPE-000001`, as `DPI_Reference.md` §5 does, and `SeedRunner` rewrites it to `INPE000000001` when loading, so a doctor token with that `inpe` can reach `pat-001` and write to `cons-042`. A database seeded before that rewrite existed keeps the old value until it is reloaded.

## CIN lookup for the pharmacy flow

**Closed 2026-12-07.** G2 resolves the CIN to an INS with G1 first, then calls S4 with the INS, which our `?patient={id}` routes already accept (`findByIdOrIns`). No CIN search, `cin` index, or duplicate-CIN handling is needed on our side. Listed in `DPI_Reference.md` §6 (point 7).

## Fraud service reads (`ms-ia-fraude`)

Seen in `main` `eb0fe1f` (2026-12-10), not run. It simulates us by default (`USE_MOCK_EXTERNAL=true`). In real mode `external_clients.py` calls `/fhir/Encounter?patient=`, `/fhir/Patient/{ins}` and `/fhir/Patient/{ins}/$everything` under `FRAUDE_G4_BASE_URL`: our routes are `/fhir/v1/mdp/...`, which no base address turns those into. It sends a fixed token (`FRAUDE_G4_TOKEN`): if that is a service token, the matrix refuses it, and this is the no-user HTTP call that reopens "Read access for other services". It also reads the doctor from `participant.individual.identifier.value`; check that against what our `Encounter` returns.

## Topic C: left to settle

The consumer is built (`conventions.md` §6). Still to agree with G2 and G1: the final topic name (an env var, `KAFKA_TOPIC_C`, default `g2.dispensation.completed`), the dead-letter topic `<topic>.dlq` and broker access for G2's producer (`DPI_Reference.md` §6, point 8). The message key does not matter to us — each dispensation is idempotent by its own `identifier` (decided 2026-12-07). The broker creates no topic by itself: someone must create the topic and its `.dlq` (same partition count).

Seen in the class repo `main` at `e8f5fee` (2026-12-09), in `ms-pharmacy-sentinel`: it reads the active prescriptions over REST, as agreed, but at `/fhir/v1/mdp/fhir/MedicationRequest` — our route has no second `fhir`, so the URL is the thing to fix on their side. It also still sends the dispensation as `POST /fhir/v1/mdp/fhir/MedicationDispense`, which we do not serve (Topic C replaced it); it has no Kafka producer yet.

**G2's side waits (decided 2026-12-10):** their code is still changing, so there is no stable baseline to compare with. Check it again once it settles; our work above does not depend on it.

Two follow-ups left by it:
- Closed 2026-12-07: the `MedicationDispense` reads (`$everything`, the search, Topic A) report the dispensed drug and expose the stored `identifier`. A dispensation that records no drug falls back to the prescription's.
- Closed 2026-12-07: the seed dispensation `disp-pres108-01` now carries `identifier` (`seed-disp-pres108-01`, a value G2 will not send), `medicament` and `atc_code`. A database seeded earlier keeps the old entry until it is reloaded.

## S3 alerts: left to settle

The abnormal-access and out-of-establishment alerts are built (`conventions.md` §3). **Real delivery checked 2026-12-08** against S3 at commit `eee5f6b` (since merged to `main`): a receptionist account logged in through `ms-identite-ins` opened three dossiers, our `macert_alerts` row turned `SENT` on the first attempt, and S3 stored the event and opened an incident. Local run with the dev profile secrets, direct calls (no gateway), the threshold lowered to 3 and shorter timers. To set outside that run: `MACERT_EVENTS_URL` and `IDENTITY_TOKEN_URI` (both default to `api-gateway`), `S4_SERVICE_CLIENT_SECRET` (nothing is sent without it), and `IDENTITY_ISSUER` equal to the issuer G1 puts in its tokens. The class code is now merged into this branch (2026-12-09): G1's updated `ms-identite-ins`, the `ms-macert-soc` client, and a shared test secret for the machine clients (`SHARED-TEST-CREDENTIALS.md` at the repo root; our client is `ms-mdp-clinique`, no scope, `aud=platform-api`). **Rerun 2026-12-09** against the real S3 and the merged `ms-identite-ins` on one local network (direct calls, no gateway, dev secrets, no dev-minted token): a real `CHU-RAB-01` receptionist read patients, and both alert types were `SENT` on the first attempt, answered `202` and held by S3 as ours (`ACCES_ANORMAL` on the day rule in one run, the night rule in another). What is left is to run the alerts against the **live gateway**, not only the local stack.

Follow-ups left by it:
- S3's `AuditEvent` read: **run 2026-12-09 by the real S3** with its own `ms-macert-soc` client (dev secret, no gateway). Its investigation read an account's accesses and parsed the date, action, dossier, establishment and IP from our Bundle, and we audited its pages under `sub=ms-macert-soc`. It found the paging bug below. Not yet run through the live gateway. We check only `sub=ms-macert-soc`, so the client's `comptes.lecture` scope does not matter.
- `ACCES_HORS_ETABLISSEMENT` — **built 2026-12-09** (`conventions.md` §3), as S3 asked. Checked on a local stack up to the queued `macert_alerts` row, then **sent to the real S3 on 2026-12-09** (`SENT`, `202`, held by S3 and grouped with the `ACCES_ANORMAL` of the same account). Decided 2026-12-09: queued about 20 min after the first such read; `MOYEN`, `GRAVE` from 5 patients; a consultation without an establishment is ignored; `GET /Encounter/{id}` by reception stays out of the read log, so consultations requested directly by id are not seen.
- **Establishment codes — resolved 2026-12-09.** One code across the platform: G3's `ms-entrepot-omop/data/etablissements.csv` (`{TYPE}-{VILLE}-{NUM}`, 9 hospitals in Fès, Rabat and Tanger). G1 emits it in `etablissement_actif`, validated against `identity.etablissements.codes` (verified in the class repo `main` at `e8f5fee`; the underscore form is retired). G5 confirmed on 2026-12-09 that it sends G1's value as `Organization/{code}`, without conversion. On our side `organizations.json` holds the 9 codes and the demo is re-based on `CHU-RAB-01`; `agent.etablissement` is still the token's value passed through verbatim. A real staff token carrying `CHU-RAB-01` ran against us on 2026-12-09 (login with CIN and one-time code on the merged `ms-identite-ins`, dossier reads, alert). Still open: pharmacies are not in G3's CSV (`PHARM-RAB-012` is our own demo value); a dev database seeded before this change keeps the old codes, because the seeder only inserts what is missing.
- The count includes every human role (a busy reception desk opening 50 dossiers in an hour raises an alert). Decided 2026-12-07: intended — no role is excluded.
- Closed 2026-12-07: the `next` link of our `AuditEvent` search is an absolute URL (`conventions.md` §5). To check at deployment: if S3 calls through the gateway, its address must match the gateway's `GATEWAY_TRUSTED_PROXIES`, or the gateway sends no `X-Forwarded-Host` and the link names our internal address. The value in `api-gateway/.env.example` covers `192.168.1.x`.
- **S3's investigation failed past 100 accesses — found 2026-12-09, worked around on our side (commit `2782b08`).** S3's `ClientHttpAuditS4` gives our `next` link to `RestClient.uri(String)`, a URI template, which encodes each `%` again: `%3A` reached us as `%253A`, we answered `400` and S3 showed a `502` with no result. The colons of a time now stay unencoded in the link (`conventions.md` §5). A `+` offset (`%2B`) would still break, but S3 sends UTC `Z`. Keep the workaround until S3 has fixed theirs (seen 2026-12-10: commit `de2cab1` on `origin/feat/g4-ms-macert-soc`, not yet in `main`, not tried against us). **To ask S3:** use `uri(URI)` instead of `uri(String)` in `ClientHttpAuditS4`; check that the gateway's 5 s response timeout (`MACERT_RESPONSE_TIMEOUT_MS`) suits an investigation of up to 10 pages; use `comptes.lecture`, because G1 answers `400` to `comptes.gestion` for their client — **done**: it is the default of `MACERT_SCOPE_COMPTES` in `main` `eb0fe1f` (account lookups not run).

## Topic B: left to settle

**Built 2026-12-10 to G5's contract** (`conventions.md` §6); the history is below. **G5's publisher is in `main` since `eb0fe1f` (2026-12-10)**, off by default (`DISCHARGE_KAFKA_ENABLED`). It sends our own `$everything` plus a `Composition` and four `application/json` documents (report, prescription, instructions, discharge decision), which we put in the stay's visit report. Checked with a message built the same way, not with their service running. The topics `g5.discharge.finalized`, its `.dlq` and `g4.discharge.sync-ack` must be created on the shared broker, which creates none by itself.

**Update 2026-12-09 — G5 sent their Topic B contract (message); it diverges from ours on every axis, and their code is behind the message.** G5's contract: topic `g5.discharge.finalized` (event type `g5.discharge.final-bundle.finalized`, `schemaVersion` 1), payload `{ eventId, eventType, schemaVersion, occurredAt, dischargeId, bundle }` where `bundle` is a **FHIR R4 Bundle** (the existing dossier plus the new discharge documents: Scribe report, ordonnance, consignes, décision de sortie); **at-least-once**, so dedup by `eventId`. G5 keeps the dossier in `WAITING_G4_SYNC` and wants a **return event** `{ eventId, SUCCESS|FAILED }` after we process it. The shared deployment plan (§4.3) ratified the name `g5.discharge.finalized` + its `.dlq`. On our side this needs: (1) the topic default/env flipped from `g5.dossier.updated` to `g5.discharge.finalized`; (2) the envelope read as `{ eventId, …, bundle }`, not `{ source, patient, consultations }`; (3) a **FHIR Bundle → internal reverse-mapper** — we only have partial write-side `fromFhir`, not the internal-doc parse `TopicBMessageReader` does today; (4) idempotency by `eventId` instead of `topic_b_offsets` (consultation version — the message has no per-consultation version); (5) a **return/ack producer** — we have none, only `TopicAProducer`. **Not yet actionable:** on class `main` at `4656d02` no G5 service has a `KafkaTemplate`, `ms-hospital-discharge`'s Kafka is `enabled: false` (preview-only `KafkaEventPreviewService`), and the message's topic/event names appear nowhere; the only event DTO present (`DischargeDossierUpdatedEvent`, topic `discharge.dossier.updated`) is an older status+invoice shape with no bundle. **Before reworking:** settle the ack contract (topic + payload); the change then stays confined to `TopicBMessage` + `TopicBMessageReader` (+ a bundle reader) + the idempotency swap + a new ack producer, leaving the `TopicBIngestionService` merge/audit/Topic-A core intact.

**Update 2026-12-10 — G5 sent a sample payload; decided to build to it as sent.** We adopt G5's topic name (`g5.discharge.finalized`), the scope they stated, and their mapping exactly as given — not re-opening it with questions. Sample envelope (fictional data): `{ eventId, eventType: "g5.discharge.final-bundle.finalized", schemaVersion: 1, occurredAt, dischargeId, bundle }`. `bundle` is a FHIR R4 `collection` whose `entry[].resource` carries at least `Patient` (INS in `identifier[].value`), `Encounter` (`status`, `class.code` e.g. `IMP`, `subject` → `Patient/{id}`) and a `DocumentReference` for the validated Scribe report (`content[].attachment`, base64 inline `data`); the real bundle also carries the existing clinical resources plus the new validated discharge documents (ordonnance, consignes, décision de sortie), exact fields per G5's FHIR generator. **At-least-once delivery → dedup on `eventId`** (not a per-consultation version — the bundle has none). G5's older transport-only example with `"entry": []` is not representative: map against this bundle shape, not that one. The key/headers accompany G5's real generated example when it lands.

**G5's REST calls — closed 2026-12-10** (class `main` `eb0fe1f`): their live client, `FhirG4DpiReadClient`, calls our `/fhir/v1/mdp` routes with the doctor's or receptionist's token. The old `HttpG4DpiClient`, which missed the prefix, is deprecated and not used. Their client is read-only: it creates and closes no consultation.

Open against G5's publisher (read in their code, 2026-12-10):
- **The discharge prescription is not a `MedicationRequest` — to fix on our side, later (decided 2026-12-10).** It arrives as one of the JSON documents and is stored only as text in the visit report: `MedicationRequest?status=active`, which a pharmacist reads, does not return it. `scenarios.md` expects it to.
  - Decided: create a real `active` prescription on the stay for each medicine G5 sends; keep the text in the report too.
  - Source: the document whose `identifier.value` ends in `:PRESCRIPTION` (an object, not a list; our `FhirDocumentReference` does not read it). Content: `prescriptionRequired`, `generalInstructions`, `justification`, `medications[]` of `medicationName`, `medicationCode`, `dosage`, `pharmaceuticalForm`, `dose`, `frequency`, `route`, `duration`, `quantity`, `instructions`, the values being free text.
  - Do not guess missing values. G5 sends no validity dates or number of refills, and does not say that `medicationCode` is ATC. The `status=active` filter looks only at `status`, so a prescription without dates is listed, and stays listed. To settle when building: whether the validity starts on the departure date.
  - Careful: when the incoming consultation carries prescriptions, `TopicBIngestionService.merge` drops the stored ones that have no dispensation. These must be added to the stay's prescriptions, not replace them.
  - Ids must be the same if the event is applied again (build them from G5's document id and the medicine's position), so that nothing is added twice and Topic C dispensations still match.
- **A stale copy can undo a change — not fixed yet; to fix on our side, later (decided 2026-12-10).**
  - Cause: G5 reads our `$everything` once, at medical validation (`MedicalDischargeValidationService`), saves it, and builds the message from that copy after departure, up to 24 h later, without reading us again (`DischargeFinalBundleService`).
  - Effect: `TopicBIngestionService` writes what the Bundle carries, so a consultation's status, class, type, reason and dates, and the patient's demographics, changed here in between are put back. Example: a stay marked `finished` after validation returns to `in-progress`. Insurance, consent, prescriptions and dispensations are not affected.
  - Proposed fix: for a patient and a consultation we already hold, leave their values alone and only add the discharge documents (visit report and files), perhaps filling values we do not have; create unknown ones from the Bundle as today. A discharge would then no longer change a stay's status: that stays with `PATCH Encounter`. This narrows the 2026-12-10 choice to apply G5's mapping as sent. Start with a test that reproduces it.
  - Found by reading both sides' code, not reproduced.
- **Our answer is not read.** They mark a discharge `PUBLISHED` as soon as the broker accepts it and have no listener on `g4.discharge.sync-ack`, so a `FAILED` goes unnoticed.
- **Size.** The whole dossier travels in each message, with its documents inline; the broker's default limit is about 1 MB. Our test message was 12 KB.
- One title is mis-encoded in their source (`Compte rendu mÃ©dical validÃ©`, the report written without Scribe) and will show that way.

Follow-ups left by it:
- **Closed 2026-12-07:** G5's copy may overwrite what S4 wrote on the same dossier (allergies, conditions, observations, attached documents, the visit report — a replaced report is not appended to `compte_rendu_history`); only insurance, consent and dispensations stay protected. We let G5 own those fields — no field-ownership logic to add.
- A narrow race: a Topic C dispensation stored between the consumer's read of a consultation and its write of `prescriptions` is lost. An optimistic check on the stored prescriptions would close it, if it matters.
- **Closed 2026-12-07:** no new patient is entered through Topic B in the project, so a dossier created there without `insurance` does not arise in practice.
- The discharge envelope names no producing service and Kafka carries no token: the audit agent is `groupe-e.unknown`.

## Topic A: left to settle

The producer is built (`conventions.md` §6). **Settled with G3 (2026-12-09):** the topic is `g4.dossier.research-consented` (setting `KAFKA_TOPIC_A`), which G3's reader listens on by default (class repo `main` at `e8f5fee`), and the message key is the INS. The shared broker creates no topic by itself.

Follow-ups left by it:
- **No outbox** — a publish that fails (broker away) is logged and dropped, then made up for by the patient's next durable change. Decided 2026-12-07: acceptable to G3; no transactional outbox needed.
- The bundle is assembled on the thread of the write. Move it to an async executor if dossiers grow large enough to slow the API.
- The Topic B consumer calls `DossierPublicationService.publishIfConsented` after each message it applies.

