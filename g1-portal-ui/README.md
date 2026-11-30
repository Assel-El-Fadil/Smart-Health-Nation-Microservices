# g1-portal-ui — Portail Opérationnel Groupe G1

Interface unifiée du Groupe G1 (*Maroc Smart Health Nation 2030*) construite en React + TypeScript + Vite.

## Vues implémentées (LOT 3)
- **Vue Réceptionniste** :
  - Vérification CNIE via le simulateur DGSN (`GET /mock-dgsn/verify?cnie=...` — cas `VALID`, `STOLEN`, `NOT_FOUND`).
  - Rapprochement INS (`POST /api/v1/ins/match` — dépendance **LOT 2**) et gestion du cycle de vie d'identité Merge / Split (`POST /api/v1/ins/merge`) + journal d'audit (`GET /api/v1/ins/merge/history`).
  - Gestion du consentement patient Loi 09-08 (`GET` / `PUT /api/v1/ins/{ins}/consent`).
- **Vue Patient** :
  - Consultation en lecture seule de la fiche INS (`GET /api/v1/ins/{ins}` — dépendance **LOT 2**).
  - Statut et mise à jour du consentement Loi 09-08 (`GET` / `PUT /api/v1/ins/{ins}/consent`).
  - Suivi des remboursements AMO (`ms-facturation-amo` — dépendance **LOTS 1 / 2 / 4 / 6**).

## Vues réservées aux autres lots
- **Simulateur FSE** : LOT 5
- **Console Agent AMO** : LOT 7

## Démarrage local
```bash
npm install
npm run dev
```
Le proxy Vite redirige `/mock-dgsn` et `/api/v1/ins` vers `http://localhost:8001` (`ms-identite-ins`) et `/api/v1/fse` vers `http://localhost:8002` (`ms-facturation-amo`), ou via `VITE_API_BASE` vers `api-gateway` (`http://localhost:8080`) une fois le LOT 1 prêt.
