# Backlog

Items noted for later (`implementation-plan.md` §11, rule 6).

## Read access for other services

G5 (Scribe, Discharge, Exchange) and G2 acting as a system get `403` on every read: no service scopes are defined yet (`DPI_Reference.md` §4.3). Agree the scopes with G1, then add them to `ReadPermissionFilter`.

## Patient `ins` claim

G1 declares the `ins` claim but does not emit it yet, so a real patient token reads nothing.

## Deployment MinIO image

The local stack uses `cgr.dev/chainguard/minio`, pinned by digest, signature not verified. Choose and check the image before any deployment.

## Seed data

`cons-042` has the doctor `INPE-000001` (old format): no token matches it, so no doctor can use the seed consultation to reach `pat-001`.

## Open: CIN lookup for the pharmacy flow

Proposed 6 Dec 2026: G2 would send the CIN straight to S4 instead of asking G1 (`/ins/match`) for the INS first. **Waiting for G1's answer; nothing is built.** If G1 needs that lookup or has already implemented it, we drop the idea. If it goes ahead: a Patient search by CIN returning the minimal Patient (INS included), an index on `cin`, and a refusal logged when two dossiers share a CIN. Our `cin` is optional and not unique. Listed in `DPI_Reference.md` §6 (point 7).

## Topic C: left to settle

The consumer is built (`conventions.md` §6). Still to agree with G2 and G1: the final topic name, the message key, the dead-letter topic `<topic>.dlq` and broker access for G2's producer (`DPI_Reference.md` §6, point 8). Until then the name is the setting `KAFKA_TOPIC_C` (default `g2.dispensation.completed`), and the broker creates no topic by itself: someone must create the topic and its `.dlq` (same partition count) on the shared broker.

Two follow-ups left by it:
- The `MedicationDispense` read mapper (Person 1) should expose the new stored `identifier`, and prefer the stored `medicament` / `atc_code` over the prescription's (`MedicationDispenseMapper` has a TODO for it). Until then `$everything` and Topic A report the **prescribed** drug on a dispensation, not the dispensed one, which `topic-a-fhir-bundle.md` says may differ. Fall back to the prescription's for dispensations stored before these fields (the seed one); update `Phase3ReadIntegrationTest` with it.
- The seed dispensation `disp-pres108-01` has no `identifier`, `medicament` or `atc_code`, which §4.2 marks required. Harmless (it is stored before the Topic C fields and excluded from the identifier index), but it does not follow the contract.

## S3 alerts: left to settle

The abnormal-access alerts are built (`conventions.md` §3) and tested against stubs: S3's `POST /api/v1/macert/evenements` does not exist yet, so nothing has been accepted by the real S3. Once it does, run one real burst and check the stored `macert_alerts` row turns `SENT`.

Follow-ups left by it:
- `ACCES_HORS_ETABLISSEMENT` is not built (documented TODO).
- The establishment: S3's reference uses G1's codes (e.g. `CHU_TETOUAN`); we send the `etablissement_actif` the token carried. The seed uses `CHU-TET-01`. Align with S3 and G1.
- The count includes every human role: a busy pharmacist or a reception desk opening 50 dossiers in an hour raises an alert. Say if some roles should be left out.
- The `next` link of our `AuditEvent` search is relative (`AuditEventReadController`, Person 1) while S3's forensic client follows it as given: a search of more than 100 events fails on its second page. Tell Person 1 and S3.

## Topic B: left to settle

The consumer is built (`conventions.md` §6) against a payload shape of our own: `{source, patient, consultations[{version, consultation}]}` in the field names of `DPI_Reference.md` §2. Still to agree with G5 and G1: the real payload (`DPI_Reference.md` §6, point 3), the final topic name, the message key (the INS or the consultation id would keep one patient's messages in order, which the version check assumes), the dead-letter topic `<topic>.dlq` and broker access for G5's producers. Until then the name is the setting `KAFKA_TOPIC_B` (default `g5.dossier.updated`), and the shared broker creates no topic by itself: someone must create the topic and its `.dlq` (same partition count). The reshaping is confined to `TopicBMessageReader` and `TopicBMessage`.

Follow-ups left by it:
- G5's copy replaces what S4 wrote on the same dossier: allergies, conditions, observations, attached documents and the visit report (a replaced report is not appended to `compte_rendu_history`). Only insurance, consent and dispensations are protected. Agree with G5 which fields it owns.
- A narrow race: a Topic C dispensation stored between the consumer's read of a consultation and its write of `prescriptions` is lost. An optimistic check on the stored prescriptions would close it, if it matters.
- A patient created by Topic B has no `insurance` (every dossier must carry it, `conventions.md` §1) and starts without research consent.
- `source` is whatever the message declares: there is no token on Kafka, so the audit agent `groupe-e.<source>` is not verified.

## Topic A: left to settle

The producer is built (`conventions.md` §6). Still to agree with G3 and G1: the final topic name, the message key (INS) and broker access for G3's consumer (`DPI_Reference.md` §6, point 2). Until then the name is the setting `KAFKA_TOPIC_A` (default `g4.dossier.research-consented`), and the shared broker creates no topic by itself.

Follow-ups left by it:
- **No outbox**: a publish that fails (broker away) is logged and dropped, then made up for by the patient's next durable change. If G3 needs every change delivered, add a transactional outbox.
- The bundle is assembled on the thread of the write. Move it to an async executor if dossiers grow large enough to slow the API.
- The Topic B consumer calls `DossierPublicationService.publishIfConsented` after each message it applies.

