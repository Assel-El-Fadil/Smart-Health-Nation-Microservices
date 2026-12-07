# Backlog

Items noted for later (`implementation-plan.md` §11, rule 6).

## Read access for other services

**Closed 2026-12-07.** Settled by G1's token contract (shared in the GC) and confirmed against the code. When a user is behind the call, G5/G2 forward that user's token and the matrix already governs it: G5 Exchange does this today (`setBearerAuth(user.accessToken())`), and `MEDECIN` / `RECEPTIONNISTE` / `PHARMACIEN` are enforced for reads and writes; dossier updates (Topic B) and dispensations (Topic C) reach us over Kafka, which carries no token. A service client is only for a call with **no user behind it** over HTTP — `client_credentials`, `sub=client_id`, no `roles`/`uid`, scopes only (the shape of the existing `ms-macert-soc` and `stats.read` branches). G1 has minted none for G5/G2 against S4 and none is requested. Messages sent to G5 and G2: forward the user token (`MEDECIN`/`RECEPTIONNISTE` for G5, `PHARMACIEN` for G2), else ask G1 for a service client + scope. **Reopen only if a group comes back needing a no-user HTTP call** — then G1 defines the scope and we add a `SCOPE_*` branch here and in `PermissionMatrix` (the comment there marks the spot).

## Patient `ins` claim

**Closed 2026-12-07.** The merged `ms-identite-ins` `AccessTokenCustomizer` emits `ins` for PATIENT accounts. (Whether G1 issues PATIENT tokens at all is a separate open item — see `implementation-plan.md` §10.)

## Deployment MinIO image

The local stack uses `cgr.dev/chainguard/minio`, pinned by digest. Signature verification is out of scope (decided 2026-12-07); the deployment image is the deployment's own choice.

## Seed data

**Closed 2026-12-07**: not a bug. The seed file writes the doctor of `cons-042` as `INPE-000001`, as `DPI_Reference.md` §5 does, and `SeedRunner` rewrites it to `INPE000000001` when loading, so a doctor token with that `inpe` can reach `pat-001` and write to `cons-042`. A database seeded before that rewrite existed keeps the old value until it is reloaded.

## CIN lookup for the pharmacy flow

**Closed 2026-12-07.** G2 resolves the CIN to an INS with G1 first, then calls S4 with the INS, which our `?patient={id}` routes already accept (`findByIdOrIns`). No CIN search, `cin` index, or duplicate-CIN handling is needed on our side. Listed in `DPI_Reference.md` §6 (point 7).

## Topic C: left to settle

The consumer is built (`conventions.md` §6). Still to agree with G2 and G1: the final topic name (an env var, `KAFKA_TOPIC_C`, default `g2.dispensation.completed`), the dead-letter topic `<topic>.dlq` and broker access for G2's producer (`DPI_Reference.md` §6, point 8). The message key does not matter to us — each dispensation is idempotent by its own `identifier` (decided 2026-12-07). The broker creates no topic by itself: someone must create the topic and its `.dlq` (same partition count).

Two follow-ups left by it:
- The `MedicationDispense` read mapper (yours) should expose the stored `identifier` and prefer the stored `medicament` / `atc_code` over the prescription's (`MedicationDispenseMapper` has a TODO). Until then `$everything` and Topic A report the **prescribed** drug, which `topic-a-fhir-bundle.md` says may differ from the dispensed one. The fallback for a dispensation without those fields is covered by `Phase3ReadIntegrationTest`'s own fixture, not the seed (which now carries them).
- Closed 2026-12-07: the seed dispensation `disp-pres108-01` now carries `identifier` (`seed-disp-pres108-01`, a value G2 will not send), `medicament` and `atc_code`. A database seeded earlier keeps the old entry until it is reloaded.

## S3 alerts: left to settle

The abnormal-access alerts are built (`conventions.md` §3) and tested against stubs: S3's `POST /api/v1/macert/evenements` does not exist yet, so nothing has been accepted by the real S3. Once it does, run one real burst and check the stored `macert_alerts` row turns `SENT`. On hold 2026-12-07: S3 is still building the endpoint.

Follow-ups left by it:
- `ACCES_HORS_ETABLISSEMENT` is not built (documented TODO).
- The establishment: we send the `etablissement_actif` the token carried, in our own codes (e.g. `CHU-TET-01`); S3's reference uses G1's (e.g. `CHU_TETOUAN`). Decided 2026-12-07 to keep ours — any mapping is on S3's side.
- The count includes every human role (a busy reception desk opening 50 dossiers in an hour raises an alert). Decided 2026-12-07: intended — no role is excluded.
- To do (decided 2026-12-07): make the `next` link of our `AuditEvent` search an absolute URL. S3's forensic client follows it as given, so the relative link fails on the second page past 100 events. The fix is in `AuditEventReadController` (read side).

## Topic B: left to settle

The consumer is built (`conventions.md` §6) against a payload shape of our own: `{source, patient, consultations[{version, consultation}]}` in the field names of `DPI_Reference.md` §2. Still to agree with G5 and G1: the real payload (`DPI_Reference.md` §6, point 3), the final topic name, the message key (the INS or the consultation id would keep one patient's messages in order, which the version check assumes), the dead-letter topic `<topic>.dlq` and broker access for G5's producers. Until then the name is the setting `KAFKA_TOPIC_B` (default `g5.dossier.updated`), and the shared broker creates no topic by itself: someone must create the topic and its `.dlq` (same partition count). The reshaping is confined to `TopicBMessageReader` and `TopicBMessage`.

Follow-ups left by it:
- **Closed 2026-12-07:** G5's copy may overwrite what S4 wrote on the same dossier (allergies, conditions, observations, attached documents, the visit report — a replaced report is not appended to `compte_rendu_history`); only insurance, consent and dispensations stay protected. We let G5 own those fields — no field-ownership logic to add.
- A narrow race: a Topic C dispensation stored between the consumer's read of a consultation and its write of `prescriptions` is lost. An optimistic check on the stored prescriptions would close it, if it matters.
- **Closed 2026-12-07:** no new patient is entered through Topic B in the project, so a dossier created there without `insurance` does not arise in practice.
- `source` is whatever the message declares: there is no token on Kafka, so the audit agent `groupe-e.<source>` is not verified.

## Topic A: left to settle

The producer is built (`conventions.md` §6). The final topic name is an env var (`KAFKA_TOPIC_A`, default `g4.dossier.research-consented`); G3 confirmed 2026-12-07 their Topic A reader is built. Still to confirm with G3/G1: the exact topic name, the INS message key and broker access (`DPI_Reference.md` §6, point 2). The shared broker creates no topic by itself.

Follow-ups left by it:
- **No outbox** — a publish that fails (broker away) is logged and dropped, then made up for by the patient's next durable change. Decided 2026-12-07: acceptable to G3; no transactional outbox needed.
- The bundle is assembled on the thread of the write. Move it to an async executor if dossiers grow large enough to slow the API.
- The Topic B consumer calls `DossierPublicationService.publishIfConsented` after each message it applies.

