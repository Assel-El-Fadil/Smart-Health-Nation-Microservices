# Backlog

Items noted for later (`implementation-plan.md` §11, rule 6).

## Topic A: treatment duration unit

`topic-a-fhir-bundle.md` shows `expectedSupplyDuration` with unit `"jours"`. The service returns `"d"` (UCUM) and accepts both on input. Align the example before G3 builds against it. Check the `daysSupply` example in the same file too.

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

Three follow-ups left by it:
- The `MedicationDispense` read mapper (Person 1) should expose the new stored `identifier`, and prefer the stored `medicament` / `atc_code` over the prescription's (`MedicationDispenseMapper` has a TODO for it).
- The seed dispensation `disp-pres108-01` has no `identifier`, `medicament` or `atc_code`, which §4.2 marks required. Harmless (it is stored before the Topic C fields and excluded from the identifier index), but it does not follow the contract.
- The "if consent, publish Topic A" step is a no-op hook (`TopicAProducer`) until the Topic A producer exists.

