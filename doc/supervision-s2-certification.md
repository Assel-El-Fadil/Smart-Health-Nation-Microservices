# Supervision (`GET /stats`) — Service S2 (`ms-certification-dm-ia`)

- **Groupe :** G4 — Gouvernance IA, Cybersécurité & DPI
- **Service :** `ms-certification-dm-ia` (S2 — Certification & Registre DM-IA)
- **URL :** `GET /api/v1/certification/stats`
- **Nom (`source`) :** `certification`
- **Authentification :** JWT émis par `ms-identite-ins` avec le scope de service `stats.read`
- **Confidentialité :** uniquement des indicateurs agrégés de fonctionnement (aucun `uid`, aucun identifiant de dossier individuel ni donnée patient)

---

## 1. Catalogue des éléments à afficher

| `code` | `libelle` | `affichage` | `donnees` | Description |
|---|---|---|---|---|
| `ia_certifiees_total` | IA médicales certifiées | `kpi` | `{"valeur": 12, "unite": "nombre"}` | Nombre d'entrées du registre public au statut `CERTIFIED`. |
| `ia_suspendues_total` | IA médicales suspendues | `kpi` | `{"valeur": 2, "unite": "nombre"}` | Nombre d'entrées du registre public au statut `SUSPENDED`. |
| `delai_moyen_instruction_jours` | Délai moyen d'instruction (jours) | `kpi` | `{"valeur": 18.4, "unite": "jours"}` | Durée moyenne en jours entre la soumission (`submitted_at`) et la décision finale (`CERTIFIED` ou `REJECTED`). |
| `dossiers_par_statut` | Dossiers de certification par statut | `barres` | `{"categories": ["DRAFT", "SUBMITTED", "UNDER_REVIEW", "COMPLEMENT_REQUESTED", "IN_EVALUATION", "EVALUATED", "CERTIFIED", "REJECTED"], "valeurs": [2, 3, 1, 1, 2, 1, 12, 3]}` | Nombre de dossiers de certification répartis par statut dans `certification_dossier`. |
| `cas_suspension_ouverts` | Cas de suspension ouverts (M2) | `kpi` | `{"valeur": 1, "unite": "nombre"}` | Nombre de cas de suspension ouverts suite à un incident S3 (statut `OPEN`). |

---

## 2. Exemple de réponse JSON (`GET /api/v1/certification/stats`)

```json
{
  "source": "certification",
  "genere_le": "2026-12-05T22:00:00Z",
  "elements": [
    {
      "code": "ia_certifiees_total",
      "libelle": "IA médicales certifiées",
      "affichage": "kpi",
      "donnees": { "valeur": 12, "unite": "nombre" }
    },
    {
      "code": "ia_suspendues_total",
      "libelle": "IA médicales suspendues",
      "affichage": "kpi",
      "donnees": { "valeur": 2, "unite": "nombre" }
    },
    {
      "code": "delai_moyen_instruction_jours",
      "libelle": "Délai moyen d'instruction (jours)",
      "affichage": "kpi",
      "donnees": { "valeur": 18.4, "unite": "jours" }
    },
    {
      "code": "dossiers_par_statut",
      "libelle": "Dossiers de certification par statut",
      "affichage": "barres",
      "donnees": {
        "categories": [
          "DRAFT",
          "SUBMITTED",
          "UNDER_REVIEW",
          "COMPLEMENT_REQUESTED",
          "IN_EVALUATION",
          "EVALUATED",
          "CERTIFIED",
          "REJECTED"
        ],
        "valeurs": [2, 3, 1, 1, 2, 1, 12, 3]
      }
    },
    {
      "code": "cas_suspension_ouverts",
      "libelle": "Cas de suspension ouverts (M2)",
      "affichage": "kpi",
      "donnees": { "valeur": 1, "unite": "nombre" }
    }
  ]
}
```
