# ms-hospital-discharge

Le compte rendu médical de sortie, son stockage temporaire local et ses endpoints sont décrits dans [DISCHARGE_REPORT.md](DISCHARGE_REPORT.md).
L'ordonnance de sortie et ses deux scénarios sont décrits dans [DISCHARGE_PRESCRIPTION.md](DISCHARGE_PRESCRIPTION.md).
Les consignes de sortie et le suivi sont décrits dans [DISCHARGE_INSTRUCTIONS.md](DISCHARGE_INSTRUCTIONS.md).
La progression et l'éligibilité médicale calculées sont décrites dans [DISCHARGE_CHECKLIST.md](DISCHARGE_CHECKLIST.md).
La validation médicale locale et le passage à la réception sont décrits dans [DISCHARGE_MEDICAL_VALIDATION.md](DISCHARGE_MEDICAL_VALIDATION.md).
La préparation MySQL, les scripts séparés et les contrats G4 à confirmer sont décrits dans [MYSQL_G4_INTEGRATION.md](MYSQL_G4_INTEGRATION.md).

| Information | Valeur |
| :--- | :--- |
| Service Name | `ms-hospital-discharge` |
| Groupe | G5 — Interopérabilité & Parcours Hospitalier |
| Rôle fonctionnel | Orchestration du workflow de sortie hospitalière, préremplissage des comptes rendus et vérification des prérequis médicaux. |
| IP Proxmox | `192.168.1.15` |
| Port | `8014` |
| Route API Gateway | `/api/v1/discharge/**` |

G5 : ajoutez ici l'implémentation du service et exposez sa documentation OpenAPI à `/docs`.

## Socle technique

Le service utilise Java 21, Maven, Spring Boot 3.5.16 et Spring Cloud 2025.0.3, comme les services G1 intégrés à Eureka. Les ébauches historiques à la racine contiennent `{{PACKAGE}}` et restent conservées hors de `src` : elles ne font pas partie du build ; leurs statuts provisoires ne sont pas le schéma officiel.

Le profil MySQL reste non validé : les tables de facturation P4 ne figurent pas dans le schéma officiel et les mappings doivent être vérifiés sur MySQL. Le service ne lance aucun script SQL et Hibernate ne modifie pas le schéma hors du profil local. Les dates JDBC sont configurées en UTC ; les identifiants de base doivent être fournis par l'environnement.

Pour MySQL, utiliser le profil explicite `mysql` avec `MYSQL_USER` et `MYSQL_PASSWORD` fournis par l'environnement ; les commandes et limites sont dans le document MySQL/G4. Le port par défaut est 8014. Ajuster `IDENTITY_JWK_SET_URI`, `IDENTITY_ISSUER` et `JWT_AUDIENCE` selon le déploiement. L'API exige un JWT G1 validé ; les droits métier restent à définir avec G1. La santé est accessible sur `/actuator/health`, les métriques sur `/actuator/prometheus`, et OpenAPI sur `/docs`.

Le dossier `database/init` est exécuté uniquement sur un volume MySQL neuf. Ne pas supprimer un volume existant pour rejouer l'initialisation : faire examiner l'état réel et prévoir une migration non destructive. Aucun mécanisme de migration supplémentaire n'est activé ici.

## Informations de passation P4

# ms-hospital-discharge — Partie P4 (Réception, Facturation de sortie & Départ)

| Information | Valeur |
| :--- | :--- |
| Service Name | `ms-hospital-discharge` |
| Groupe | G5 — Interopérabilité & Parcours Hospitalier |
| Périmètre implémenté | P4 : Espace Réceptionniste, recherche patient INS, facturation de sortie G5, confirmation du départ, aperçu événement Kafka |
| Port | `8014` |
| Interface locale | `http://localhost:8014/` |
| OpenAPI / Swagger | `http://localhost:8014/docs` |

## Lancement en local (profil `local` explicite)

Le profil `local` utilise une base H2 en mémoire (`discharge_db` en mode MySQL) et un jeu de données fictives (`TEST-INS-001`, `TEST-INS-002`, `TEST-INS-003`) pour tester immédiatement sans dépendre des autres services :

```powershell
cd ms-hospital-discharge
mvn spring-boot:run '-Dspring-boot.run.profiles=local'
```

Puis ouvrir :
- UI Réceptionniste : `http://localhost:8014/`
- Swagger UI : `http://localhost:8014/docs`
- La base H2 en mémoire est recréée à chaque démarrage. Les identités fictives ne sont actives que dans ce profil ; les requêtes médicales locales utilisent `X-Local-Role: MEDECIN`, les requêtes de réception utilisent l'identité locale par défaut.

Pour lancer les tests :

```powershell
cd ms-hospital-discharge
mvn test
```

## Préparation MySQL et API G4

Activer le profil `mysql` :

```powershell
mvn spring-boot:run "-Dspring-boot.run.profiles=mysql"
```

Ce profil est expérimental et ne constitue pas une validation MySQL. Les tables de facturation P4 manquent au schéma officiel et leur propriété reste à confirmer avec G1/P4. Aucun contrat G4 réel n'est établi ; les documents médicaux et la validation médicale ne sont pas disponibles dans ce profil. Voir [MYSQL_G4_INTEGRATION.md](MYSQL_G4_INTEGRATION.md).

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
