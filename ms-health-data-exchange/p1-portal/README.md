# ms-health-data-exchange — P1 et P2

Ce module regroupe le frontend professionnel, le contexte P1 et le workflow P2 de demandes de partage interhospitalier. P2 persiste les demandes et leur historique dans `exchange_db`; il ne stocke jamais le contenu des documents. Les identifiants patient restent des références vers G4, propriétaire du DPI.

## Démarrage local

Prérequis : JDK 17. Depuis la racine du dépôt :

```powershell
.\api-gateway\mvnw.cmd -f ms-health-data-exchange\p1-portal\pom.xml spring-boot:run
```

Le service est accessible sur `http://localhost:8013`. Le lancement direct utilise une base H2 en mémoire. Pour tester avec persistance MySQL, lancer `docker compose up -d --build mysql ms-health-data-exchange`. En mode local, choisir un compte de démonstration :

- `doctor-demo` : médecin fictif, affecté à Rabat et Casablanca ;
- `receptionist-demo` : réceptionniste fictive, affectée uniquement à Rabat.

INS de démonstration : `INS-DEMO-001` et `INS-DEMO-002`. Les comptes, patients, établissements, décisions mock et documents du mode démo sont fictifs. Ne jamais utiliser ce mode avec des données réelles.

## API interne G5

Ces routes sont des endpoints internes G5, pas des routes de G1 ou G4 :

```text
GET  /api/v1/auth/config
POST /api/v1/auth/mock-login
GET  /api/v1/auth/me
GET  /api/v1/patients/search?ins={INS}
GET  /api/v1/patients/{INS}
GET  /api/v1/patients/{INS}/encounters
GET  /api/v1/patients/{INS}/clinical-summary
GET  /api/v1/encounters/{encounterId}?patientIns={INS}&patientReference={g4PatientId}

GET  /api/v1/exchange/options
POST /api/v1/exchange/requests
GET  /api/v1/exchange/requests?status=&patientIns=&sourceHospitalId=&createdFrom=&createdTo=
GET  /api/v1/exchange/requests/{requestId}
GET  /api/v1/exchange/requests/{requestId}/events
GET  /api/v1/exchange/requests/{requestId}/documents
GET  /api/v1/exchange/requests/{requestId}/documents/{documentId}/content
```

Les appels protégés nécessitent un jeton Bearer et l'en-tête `X-Active-Hospital-Id`. Les demandes P2 sont réservées aux médecins, limitées au médecin demandeur et à son établissement actif. Patient, médecin demandeur et établissement cible sont dérivés ou vérifiés côté serveur; le client ne peut pas choisir le statut.

## Workflow P2

Depuis un dossier P1, un médecin peut ouvrir « Demander un document externe ». Le patient et sa référence G4 sont vérifiés auprès du connecteur G4; l'Encounter facultatif est aussi vérifié. Les demandes, décisions et consultations sont historisées dans `exchange_requests` et `exchange_request_events`. Le document lui-même n'est jamais stocké dans MySQL.

En mode mock uniquement, la liste fictive des établissements et catégories est fournie pour la démonstration. En mode OIDC, les options sont vides tant que les listes issues des référentiels réels ne sont pas configurées par `APP_EXCHANGE_HOSPITAL_IDS` et `APP_EXCHANGE_DOCUMENT_CATEGORIES`.

Par défaut, le mode démo laisse la demande en attente et interdit l'accès documentaire. Pour démontrer explicitement des scénarios fictifs, `APP_EXCHANGE_MOCK_DECISION` accepte `AUTHORIZED`, `REJECTED` ou `EXPIRED`; cette décision configurée n'est utilisée que par `APP_AUTH_MODE=mock`. Après une autorisation fictive, le connecteur retourne un texte fictif sans contenu clinique réel. En mode OIDC, les demandes restent en attente jusqu'à l'intégration d'un fournisseur d'autorisation réel.

Le médecin demandeur est obtenu depuis la revendication JWT `inpe` ou `professional_id`, et le sujet JWT est conservé comme acteur des événements. G1 doit confirmer la revendication professionnelle réellement émise. Les routes G4 de recherche et récupération de documents n'étant pas confirmées, le mode FHIR réel répond « service indisponible » pour ces opérations.

Le lancement direct utilise H2 en mémoire. Compose connecte le service à MySQL `exchange_db` et applique le schéma initial. Le script d'initialisation MySQL ne se rejoue pas si le volume `mysql_data` existe déjà; le démarrage du service met à niveau les colonnes P2 manquantes de la table d'échange.

## Authentification G1 et DPI G4

Par défaut, `APP_AUTH_MODE=mock` active uniquement les comptes fictifs. En mode réel, `APP_AUTH_MODE=oidc` exige `G1_ISSUER_URI` et `G1_AUDIENCE`, valide la signature, `iss`, `exp`/`nbf` et `aud`. Le login navigateur et les claims de rôle, d'établissement et d'identifiant professionnel doivent être confirmés avec G1.

Par défaut, `APP_G4_MODE=mock`. `APP_G4_MODE=fhir` active l'adaptateur HTTP FHIR R4 selon les routes documentées dans `DPI_Reference.md` : `GET /fhir/Patient/{ins}`, `GET /fhir/Patient/{ins}/$everything` et `GET /fhir/Encounter?patient={ins}`. Il transmet le jeton validé par G1. Le mode FHIR exige `APP_AUTH_MODE=oidc`, `G1_ISSUER_URI`, `G1_AUDIENCE` et `G4_BASE_URL`. Les droits G4, l'audience et les routes documentaires restent à valider avec G4.

## Tests

```powershell
.\api-gateway\mvnw.cmd -f ms-health-data-exchange\p1-portal\pom.xml test
```

Pour le parcours manuel P2 dans IntelliJ, ouvrir `requests/p2-exchange-test.http`. Par défaut, la demande reste en attente et l'accès documentaire doit retourner `403`. Pour le parcours complet fictif, définir `APP_EXCHANGE_MOCK_DECISION=AUTHORIZED` dans la configuration de lancement IntelliJ, redémarrer et rejouer les requêtes.
