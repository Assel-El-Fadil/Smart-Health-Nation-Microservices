# ms-hospital-discharge — Partie P4 (Réception, Facturation de sortie & Départ)

| Information | Valeur |
| :--- | :--- |
| Service Name | `ms-hospital-discharge` |
| Groupe | G5 — Interopérabilité & Parcours Hospitalier |
| Périmètre implémenté | P4 : Espace Réceptionniste, recherche patient INS, facturation de sortie G5, confirmation du départ, aperçu événement Kafka |
| Port | `8014` |
| Interface locale | `http://localhost:8014/` |
| OpenAPI / Swagger | `http://localhost:8014/docs` |

## Lancement en local (profil `local` par défaut)

Le profil `local` utilise une base H2 en mémoire (`discharge_db` en mode MySQL) et un jeu de données fictives (`TEST-INS-001`, `TEST-INS-002`, `TEST-INS-003`) pour tester immédiatement sans dépendre des autres services :

```powershell
cd ms-hospital-discharge
mvn spring-boot:run
```

Puis ouvrir :
- UI Réceptionniste : `http://localhost:8014/`
- Swagger UI : `http://localhost:8014/docs`
- Console H2 : `http://localhost:8014/h2-console` (`jdbc:h2:mem:discharge_db`, user `sa`, sans mot de passe)

Pour lancer les tests :

```powershell
cd ms-hospital-discharge
mvn test
```

## Lancement avec MySQL et API G4 réelle

Activer le profil `mysql` :

```powershell
mvn spring-boot:run -Dspring-boot.run.profiles=mysql
```

Variables utiles : `MYSQL_HOST`, `MYSQL_PORT`, `MYSQL_DB`, `MYSQL_USER`, `MYSQL_PASSWORD`, `G4_DPI_BASE_URL`.

## Endpoints P4 exposés

| Méthode | Route | Rôle |
|---|---|---|
| `GET` | `/api/reception/patients/{ins}` | Recherche patient par INS (adaptateur G4) |
| `GET` | `/api/reception/patients/{ins}/encounters` | Liste des séjours/consultations du patient |
| `GET` | `/api/reception/discharges?status=...` | Liste des dossiers de sortie de l'établissement actif |
| `GET` | `/api/reception/discharges/{id}` | Détail administratif + étapes P3 (lecture seule) + facture + aperçu Kafka |
| `POST` | `/api/reception/discharges/{id}/invoice` | Générer la facture de sortie dans G5 (idempotent) |
| `GET` | `/api/reception/discharges/{id}/invoice` | Consulter la facture du dossier |
| `GET` | `/api/reception/invoices/{invoiceId}` | Consulter une facture par ID |
| `POST` | `/api/reception/discharges/{id}/confirm-departure` | Confirmer le départ effectif et synchroniser G4 |
