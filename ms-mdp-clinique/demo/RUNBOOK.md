# Demo video: `ms-mdp-clinique` and the services around it

Three takes, filmed one at a time and cut together, with no narration. Each take has its own services and data, uses
3 to 4 GB (take 3, with G2's pharmacy, about 4.5 GB), and starts with one command. Other teams' code is built
unchanged. All accounts and data are throwaway.

## Before filming

- Docker Desktop running, and no other stack up (the `verify/` modes use the same ports).
- Everything below is run from `ms-mdp-clinique/demo/`.
- Use a recorder that captures the whole screen (OBS Studio, for example): Windows' Win+G records one window only.
- Open two terminals (**A** for commands, **B** for `python demo.py codes`, which prints each login code). Make A at
  least 120 characters wide, with large text, so the access log does not wrap.
- Restart B after every `up` (Ctrl+C, then the same command): left running, it misses the new codes.
- Open one private browser window. Take 3 needs a second one, **in another browser** (below).
- Close every private window between takes: takes 1 and 3 serve different apps at `:5173`.
- Click through each take once by hand before recording it.
- The first `up` of each take builds images and takes several minutes. Do it the day before.
- Rehearse a take: `python demo.py up N`, then `node rehearse.mjs N` (clicks through it in a hidden Chrome and ends
  with `ALL PASSED`). Then `python demo.py up N` again: the rehearsal uses up the data.
- Start over at any point: `python demo.py up N`. Stop everything: `python demo.py down`.
- Times printed by the services are UTC.

| Address | What it is |
|---|---|
| http://localhost:8761 | G1's service registry |
| http://localhost:5173 | G1's space selector (take 1); G2's pharmacy (take 3) |
| http://localhost:5174 | Our patient portal |
| http://localhost:5176 | S3's UI (take 2) |
| http://localhost:8081 | Our stored data (mongo-express) |

## Take 1: a patient and their dossier (G1)

`python demo.py up 1`, and `python demo.py codes` in terminal B.

| # | You do | The viewer sees |
|---|---|---|
| 1 | Open `:8761` | G1's registry listing `MS-MDP-CLINIQUE`, `API-GATEWAY`, `MS-IDENTITE-INS` |
| 2 | Open `:5173`, **Se connecter**, CIN `CD789012`, the code from B | G1's login, then one tile: **Mon dossier médical** |
| 3 | **Ouvrir** | Our portal opens in a new tab, already signed in (no second code) |
| 4 | Scroll to **Consultations**, **Télécharger**, open the file | The document, from our storage |
| 5 | **Consentement**, tick the box | The research consent on |
| 6 | Open `:8081/db/mdp/patients/%22pat-900%22`, scroll to `research_consent` | `granted: true`, `updated_by: 'patient'` |
| 7 | A: `python demo.py audit 8` | Her reads, the download and the consent change in our access log |
| 8 | Optional: **Déconnexion** in the portal, wait 15 s, reload the selector tab | The selector asks to sign in (G1's single logout) |

## Take 2: suspicious access (S3)

`python demo.py up 2`, and `python demo.py codes` in terminal B.

| # | You do | The viewer sees |
|---|---|---|
| 1 | A: `python demo.py reception` | A receptionist signs in and 52 patients scroll past |
| 2 | A: `python demo.py alerts` (about 1 minute) | Two alerts, queued then `SENT`; what we send holds no name and no INS |
| 3 | Open `:5176`, sign in with CIN `AN700002`, the code from B | S3's CERT analyst dashboard |
| 4 | **File des incidents**, open the incident, tab **Alertes regroupées** | Both alerts, from `ms-mdp-clinique`, grouped by S3 |
| 5 | **Qualifier l'incident**, type a justification, **Qualifier** | Status changes (required before investigating) |
| 6 | Tab **Enquête M4** (already filled in), **Lancer l'enquête** | 104 accesses, read live from our audit log through G1's gateway |
| 7 | A: `python demo.py audit 6` | `ms-macert-soc … forensic_search`: S3's reading is logged too |

The investigation's IP column shows the gateway's address, not the receptionist's computer: we record who connected to
us and do not trust forwarded headers yet (`conventions.md` §4).

## Take 3: hospital discharge, pharmacy and research (G5, G2, G3)

`python demo.py up 3`, and `python demo.py codes` in terminal B. The pharmacist needs a private window in **another
browser** than the patient's (Edge beside Chrome, for example): in the same one, G1's single sign-on signs the pharmacy
in as Salma. A second private window of the same browser is not enough, private windows share their sign-in.

| # | You do | The viewer sees |
|---|---|---|
| 1 | Open `:5174`, CIN `CD789012`, **Consentement**, tick the box. **Before step 3**, or nothing reaches G3 | Consent on |
| 2 | A: `python demo.py discharge` | The doctor's steps in G5's real service, each answered (no G5 screen in this stack, so a script calls its API) |
| 3 | A: `python demo.py departure` | Invoice, departure, then what we merged into the dossier |
| 4 | A: `python demo.py topic B`, then `python demo.py topic A` | G5's message to us, then ours for research |
| 5 | A: `python demo.py research` | G3 accepted it: a pseudonym in its Rabat region, her name and INS nowhere in its database |
| 6 | Reload the portal, scroll to **Consultations** | Stay finished, discharge report, two new prescriptions |
| 7 | Other browser: `:5173/pharmacien/dispensation`, **Se connecter**, CIN `PH700001`, the code from B | G2's pharmacy, signed in as Hind in Pharmacie Agdal |
| 8 | **CIN du patient** `CD789012`, **Chercher les prescriptions** | Her coverage (from G1) and her active prescriptions, read live from us |
| 9 | Pick **Paracétamol** (`pres-g5-…`), product `PARA-500`, quantity 15, 5 days, **Confirmer la remise** | « Remise enregistrée », « Délivrance transmise » |
| 10 | A: `python demo.py topic C` | The message G2's service published, on its private-pharmacy topic |
| 11 | Reload the portal | **Dispensé le …** under Paracétamol |
| 12 | A: `python demo.py audit 14` | The pharmacist's read and the recorded dispensation in our access log |
| 13 | A: `python demo.py topic A`, then `python demo.py research` | A second message, ingested by G3 too |

Do steps 8 and 9 within 10 minutes of each other: after that G2's pharmacy forgets the search, and step 8 has to be
done again.

Two things visible on screen come from G5's side: a section title reads « Compte rendu mÃ©dical validÃ© » (their
encoding), and « Validé par : » shows a user number.

## What connects to us

"Run" means seen working locally on 2026-12-10 (G2: 2026-12-11, its code as of `2b3e667c`). "Read" means checked in
their code only.

| Service | What goes which way | Works? | Known by | Take |
|---|---|---|---|---|
| G1 identity | Its tokens to us; we ask it for our own token | Yes | Run | 1, 2, 3 |
| G1 registry | We register | Yes | Run | 1, 2, 3 |
| G1 gateway | Calls to us pass through it | Yes | Run | 1, 2, 3 |
| G1 space selector | Links a patient to our portal | Yes | Run | 1 |
| S3 `ms-macert-soc` and its UI | Our alerts to S3; S3 reads our audit log | Yes | Run | 2 |
| G5 `ms-hospital-discharge` | It reads our dossier; its discharge reaches us on Topic B | Yes | Run | 3 |
| G5 `ms-health-data-exchange` | It would read our dossier and documents (its default is mock data) | Not known | Read | none |
| G5 `ms-medical-scribe` | Nothing: its publication to us is simulated. Its AI is an external service (Groq) | No link | Read | none |
| G2 `ms-pharmacy-sentinel` | It reads active prescriptions; dispensations to us on Topic C (two topics, one per sector) | Yes (private sector run; public by our tests only) | Run | 3 |
| G3 `ms-entrepot-omop` | Consumes Topic A (run); can call `/stats` (off by default, not run) | Yes for Topic A | Run | 3 |
| `ms-ia-fraude` | Would read dossiers; simulated by default | **No** | Read | none |

## To ask the other teams

- **G2:** nothing blocking. When convenient, remove the second `fhir` in `/fhir/v1/mdp/fhir/...`
  (`DispensationClients.FHIR_PATH`), so that we can drop our second route.
- **Whoever runs the Kafka broker:** add `g2.dispensation.private.completed` and `g4.dispensation.public.completed`
  to `scripts/create-kafka-topics.sh` (it creates only the old single topic).
- **G5:** fix the mis-encoded title; make `eventId` unique; turn the publisher on for the deployment; close the stay
  at discharge.
- **Fraud service:** call `/fhir/v1/mdp/...`, and agree which token it uses.

## What differs from the deployment

Plain `localhost` addresses instead of the server's; login codes read from a log instead of e-mail; short waits for
the alerts (take 2) and short tokens (take 1, so that logout shows quickly); G5 on an in-memory database without its
Scribe; of G3, only its Kafka consumer and database. Of G2 (take 3): its pharmacy is not in G1's registry, and its
office, pharmacist assignment, catalogue and stock are rows `demo.py` writes into its database. G2 reads prescriptions
at a path with `fhir` twice, which we answer as well as our own.
