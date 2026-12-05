# ms-hospital-discharge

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

La base `discharge_db` doit exister sur MySQL 8 avec le schéma initial déjà appliqué. Le service ne lance aucun script SQL et Hibernate ne modifie pas le schéma (`ddl-auto=none`). Après création des entités, activer `validate` et vérifier sa couverture. Les dates JDBC sont configurées en UTC ; si `DATABASE_URL` est remplacée, conserver `connectionTimeZone=UTC&forceConnectionTimeZoneToSession=true`. Le schéma initialise la base en utf8mb4. Le mot de passe est fourni par l'environnement.

Exemple PowerShell local, après création d'un compte MySQL disposant des droits nécessaires et initialisation de la base :

```powershell
$env:DATABASE_USERNAME = '<utilisateur>'
$env:DATABASE_PASSWORD = '<mot de passe>'
mvn test
mvn package
mvn spring-boot:run
```

Le port par défaut est 8014. Variables optionnelles : `DATABASE_URL`, `SERVER_PORT`, `EUREKA_URL`, `EUREKA_PREFER_IP_ADDRESS`, `IDENTITY_JWK_SET_URI`, `IDENTITY_ISSUER`, `JWT_AUDIENCE`. Les valeurs par défaut de l'identité correspondent à G1 en local ; ajuster les adresses et l'audience selon le déploiement. L'API exige un JWT G1 validé ; les droits métier restent à définir avec G1. La santé est accessible sur `/actuator/health`, les métriques sur `/actuator/prometheus`, et OpenAPI sur `/docs`. Protéger l'accès réseau aux endpoints techniques lors du déploiement.

Le dossier `database/init` est exécuté uniquement sur un volume MySQL neuf. Ne pas supprimer un volume existant pour rejouer l'initialisation : faire examiner l'état réel et prévoir une migration non destructive. Aucun mécanisme de migration supplémentaire n'est activé ici.
