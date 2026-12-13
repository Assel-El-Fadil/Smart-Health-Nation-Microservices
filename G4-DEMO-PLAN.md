# G4 Live Presentation Plan (`G1 → G2 → G3 → G4 [2 members] → G5`)

Prepared from live state verified in [results.txt](results.txt) and [G4-DEPLOY-RUNBOOK.md](G4-DEPLOY-RUNBOOK.md).

## 0. Ground Rules (Keep Everything Safe)
- **Do NOT touch `pat-900` (`Benali Salma`)**: keep `cons-900`, `cons-901`, `cons-902`, `pres-900`, and her MinIO PDFs intact for G5.
- **Do NOT delete `RadioScan 2.0` (`CERT-IA-2026-001`) or `INC-2026-0034`**: keep them as already-verified reference data.
- **Do NOT rebuild the 4 Java services** on the G4 LXC (`172.16.1.224`) and **never run `dc down -v`** (which wipes DB volumes and hand-made data).
- Only add/build the new `g4-governance-ui` frontend container (Node/Vite only, no Maven).

---

## 1. Pre-Demo Preparation Checklist

### A. G1 Control Plane (`172.16.1.241` — with G1's help)
1. **Verify G1 identity compose/env**: share G1's current compose/`.env` key names so there are zero mismatches.
2. **Add login for `pat-001` (`Alaoui Salma`)**:
   - Ensure MPI `patient` row exists: `ins = INS-0000000001`, `cnie = L123456`, `nom = Alaoui`, `prenom = Salma`, `statut = QUALIFIEE`.
   - Create patient login via `POST /api/v1/ins/comptes/patients` with a readable email (e.g., `tahaessamit22+alaoui@gmail.com`).
3. **Register `g4-governance-ui` (`http://172.16.1.224:5175`) on G1**:
   - In `ms-identite-ins/.env` (`g1-portal` client, already shared by multiple frontends):
     - Append `http://172.16.1.224:5175/auth/callback` to `G1_PORTAL_REDIRECT_URIS`.
     - Append `http://172.16.1.224:5175/` to `G1_PORTAL_POST_LOGOUT_REDIRECT_URIS`.
   - In `api-gateway/.env`:
     - Append `http://172.16.1.224:5175` to `CORS_ALLOWED_ORIGINS`.
   - Restart `ms-identite-ins` and `api-gateway` (verify `OAuth2 client 'g1-portal' updated` in logs).

### B. G4 Code & Deploy (`g4-governance-ui` on `:5175`)
- **Workflow**: edit locally → commit & push to `main` → `git pull` on G4 LXC (`172.16.1.224`) → `dc up -d --build g4-governance-ui`.
  - Avoid pasting long Dockerfiles/configs directly over SSH.
- **Files to add locally**:
  - `g4-governance-ui/Dockerfile` (Node 22 Vite build + nginx 1.27, matching `ms-macert-soc/ui/Dockerfile`).
  - `g4-governance-ui/nginx.conf.template` (proxies `/api/v1/ai-grc/`, `/api/v1/certification/`, `/oauth2/token`, `/oauth2/revoke` to `${GATEWAY_URL}` = `http://172.16.1.241:8080`).
  - Add `g4-governance-ui` service on port `5175:80` in `deploy-compose.g4.yml` (`VITE_G1_ISSUER=http://172.16.1.241:8080`, `VITE_G1_CLIENT_ID=g1-portal`, `VITE_G1_REDIRECT_URI=http://172.16.1.224:5175/auth/callback`).

### C. G4 Clean Seed Data (In-Place Mongo & Postgres — No Volume Wipe)
1. **S4 (`mdp-mongo` — `pat-001`)**:
   - Set `pat-001.research_consent.granted = false` so Member 1 can demonstrate turning consent **ON** live in `:5174`.
   - Verify `cons-042` (`doctor.inpe = INPE000000012`, `pres-108` active, `doc-cons042-01` → `patient-001/consult-042/bilan-sanguin.pdf`) downloads cleanly in `mdp-portal :5174` once `pat-001` has a login.
2. **S1 + S2 (`ai-grc-postgres` + `cert-postgres`, Option A)**:
   - Seed 1 **pre-certified AI**: **`DermaScan` `1.4`** (S1 `REGISTERED`, `MEDIUM` → S2 `CERTIFIED`, certificate **`CERT-IA-2026-002`**) so Member 2 can suspend a `CERTIFIED` AI live via `S3 → M2 → S2`.
   - Keep `RadioScan 2.0` (`CERT-IA-2026-001`, `SUSPENDED`) untouched.
3. **S3 (`macert-postgres`)**:
   - Keep `INC-2026-0001` (`DECLARE`, `compte_uid = 13`, `FUITE_DONNEES`) untouched so Member 2 can qualify it and run **Enquête M4** live.

### D. G2 Coordination & Demo Laptop Setup
- **G2**: Confirm G2 dispenses against `pat-001` (`INS-0000000001`, prescription `pres-108`) during G2's demo slot (Topic C `g2.dispensation.private.completed`).
- **Demo laptop Chrome flags** (`chrome://flags/#unsafely-treat-insecure-origin-as-secure`):
  - Add `http://172.16.1.224:5175` and `http://172.16.1.224:5176` (comma-separated) and relaunch Chrome before the presentation (required by `crypto.subtle` PKCE over plain HTTP).
- **Pre-demo sanity check**: test `pat-001` login + PDF download on `:5174`, `g4-governance-ui` login on `:5175`, and `macert-front` login on `:5176`.

---

## 2. Live Presentation Split (G4 — 2 Members)

### Member 1 — Clinical Record & Patient Portal (`ms-mdp-clinique` + `mdp-portal :5174`)
Patient used: **`pat-001` (`Alaoui Salma`, `INS-0000000001`, CIN `L123456`)**

1. **Patient Login**: Log into `http://172.16.1.224:5174` as `L123456` (CIN + emailed OTP).
2. **Dossier & MinIO PDF**: Show `cons-042`, allergies (`Pénicilline`), condition (`Hypertension artérielle`), and download `bilan-sanguin.pdf` from MinIO (`s4-dossiers`).
3. **Topic C Dispensation (from G2)**: Show `pres-108` and the dispensation recorded from Kafka Topic C (`g2.dispensation.private.completed`).
4. **Consent & Topic A (to G3)**:
   - Open the consent tab (`Désactivé` initially) → toggle research consent **ON** (`Activé`).
   - Explain/show that subsequent clinical updates / dispensations publish the pseudonymised FHIR bundle to Kafka Topic A (`g4.dossier.research-consented`) for G3.
5. **Audit & Handoff to G5**: Show S4 audit trail (`audit_events`) logging every read/write/denial, and confirm `pat-001` / `pat-900` (`cons-042` / `cons-900`, `INPE000000012`) are ready for G5's doctor flow.

---

### Member 2 — AI Governance & Cyber SOC (`macert-front :5176` + `g4-governance-ui :5175`)

#### Part 1: Cyber SOC & Live M4 Forensic Audit (`macert-front :5176`)
1. Sign in as CERT Analyst **`T900101`** on `http://172.16.1.224:5176`.
2. Open **`INC-2026-0001`** (automatic `ACCES_HORS_ETABLISSEMENT` alert from S4 on receptionist `TT123456` / uid `13` accessing Tazi Karim at `CHU-RAB-01`).
3. **Qualifier** the incident (`DECLARE → QUALIFIE`).
4. Open **Enquête M4** → run live query against S4's `audit_events` for account `13` → inspect returned access metadata (`aud-208`, zero medical data exposed) and attach CSV evidence.

#### Part 2: S1 → S2 AI Registry & Certification (`g4-governance-ui :5175`)
1. **`R900001` (Chercheur)**: Declare a new AI (e.g., **`CardioTriage` `1.0`**) in S1.
2. **`T900104` (Agent Agence)**: Claim it in S1, validate risk class, mark requirements compliant, publish to S1 registry.
3. **`R900001` (Chercheur)**: Open certification dossier in S2, upload 2 documents, submit.
4. **`T900104` (Agent Agence)**: Claim S2 dossier, run evaluation on a sealed test set, finalize report.
5. **`CM700001` (Comité)**: Decide **`CERTIFIED`** → generates **`CERT-IA-2026-003`** on the public registry.

#### Part 3: S3 → M2 → S2 Live AI Suspension (`:5176` → `:5175`)
1. **`T900103` (Déclarant Hôpital)** on `:5176`: Declare an `INCIDENT_IA` (`GRAVE`) on **`DermaScan` `1.4`** (`CERT-IA-2026-002`).
2. **`T900101` (Analyste CERT)** on `:5176`: Qualify it → **Notification M2** tab automatically sends alert to S2 and receives `DOS-CERT-2026-002`.
3. **`CM700001` (Comité)** on `:5175`: Open the suspension case and confirm suspension (`CONFIRMED`).
4. Show **`CERT-IA-2026-002`** flipped to **`SUSPENDED`** in S2's public registry, and S2's `SUSPENDU` decision reflected in S3's **Notification M2** tab.

---

## 3. Live Accounts & Mailboxes Reference (from G1 MySQL)

| Role | CIN | uid | Email (OTP recipient) | Used by |
|---|---|---|---|---|
| `PATIENT` (`pat-001`) | `L123456` | *(to be created by G1)* | `tahaessamit22+alaoui@gmail.com` *(suggested)* | Member 1 (`:5174`) |
| `ANALYSTE_CERT` | `T900101` | `2` | `tahaessamit22+analyste@gmail.com` | Member 2 (`:5176`) |
| `DECLARANT_HOPITAL` | `T900103` | `4` | `tahaessamit22+rssi@gmail.com` | Member 2 (`:5176`) |
| `MEMBRE_COMITE_CERT` | `CM700001` | `15` | `tahaessamit22+comite@gmail.com` | Member 2 (`:5175`) |
| `AGENT_AGENCE` | `T900104` | `5` | `achrafes125432160@gmail.com` | Member 2 (`:5175`) |
| `CHERCHEUR` | `R900001` | `6` | `douae.moeniss@gmail.com` | Member 2 (`:5175`) |
| `MEDECIN` (G5) | `AF123456` | `12` | `bbenkrimen@gmail.com` | G5 (`INPE000000012`) |
