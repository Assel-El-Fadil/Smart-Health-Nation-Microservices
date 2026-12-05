# ms-recherche

| Information | Valeur |
| :--- | :--- |
| Service Name | `ms-recherche` |
| Groupe | G3 — Health Data Hub |
| Rôle fonctionnel | Soumission et validation comité des projets de recherche, accès sécurisé aux données autorisées et registre du diabète. |
| IP Proxmox | `192.168.1.13` |
| Port | `8007` |
| Route API Gateway | `/api/v1/recherche/**` |

G3 : ajoutez ici l'implémentation du service et exposez sa documentation OpenAPI à `/docs`.

## Structure

Backend Spring Boot 3.5 / Java 21 (`ms-recherche/`), frontend React + Vite (`ms-recherche/recherche-ui/`).
Le gateway ne retire pas le préfixe : toutes les routes sont sous `/api/v1/recherche`.

```
ms-recherche/src/main/java/com/g3/msrecherche
├── config/       SecurityConfig, CorsConfig, OpenApiConfig, RestClientConfig, RechercheProperties
├── security/     PlatformRole, PlatformJwtAuthenticationConverter (claim "roles" INS), CurrentUser
├── controller/   ProjetController (P1) · ComiteController (P2) · Cohorte/Extraction/Registre/AuditController (P3)
├── service/      ProjetService (P1) · ComiteService (P2) · Cohorte/Extraction/Registre/AuditService (P3)
├── repository/   ProjetRepository, DecisionComiteRepository, JournalAuditRepository
├── entity/       Projet, StatutProjet, DecisionComite, TypeDecision, JournalAudit
├── dto/          ErrorResponse · comite/ (P2) · un sous-package par fonctionnalité
├── mapper/       ComiteMapper (P2) : entités → DTO
├── exception/    GlobalExceptionHandler, ResourceNotFoundException, BusinessException
└── client/       EntrepotOmopClient (ms-entrepot-omop, 8006)
resources/db/migration   Flyway, schéma PostgreSQL "recherche"
```

```
recherche-ui/src
├── api/          client.ts (fetch + Bearer), projets.ts (P1), comite.ts (P2), cohortes.ts (P3)
├── auth/         token.ts (JWT INS), RequireRole.tsx
├── components/   layout/Layout.tsx
├── pages/chercheur/   P1 : accueil, soumission, suivi, détail · P3 : cohortes, extraction, registres
└── pages/comite/      P2 : accueil, demandes, détail, décision
```

## Base de données

ms-recherche a **sa propre base PostgreSQL** `recherche_db` (conteneur `recherche-postgres` du
`docker-compose.yml` racine), séparée de `data-hub-postgres` (ms-entrepot-omop). Les données OMOP
sont lues via l'API de ms-entrepot-omop (`EntrepotOmopClient`), jamais directement en base.

Configuration : variables `RECHERCHE_POSTGRES_*` du `.env` **racine** (voir `.env.example` racine).
Lancé depuis `ms-recherche/`, Spring Boot lit ce fichier automatiquement (`../.env`).

## Lancer en local

```powershell
# À la racine du dépôt : la base seule, sur localhost:5433
docker compose up -d recherche-postgres

cd ms-recherche
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=dev"   # http://localhost:8007/docs

cd recherche-ui; npm install; npm run dev     # http://localhost:5174/comite
```

Tout en conteneurs : `docker compose up -d --build recherche-postgres ms-recherche` à la racine.

pgAdmin : serveur `localhost`, port `5433`, base `recherche_db`, utilisateur `recherche`,
mot de passe `RECHERCHE_POSTGRES_PASSWORD`. Les tables sont dans *Schemas → recherche*.
