# ms-health-data-exchange — P1 et P2

Ce module regroupe le frontend professionnel, le contexte P1 et le workflow P2 de demandes de partage interhospitalier. P2 persiste les demandes et leur historique dans `exchange_db`; il ne stocke jamais le contenu des documents. Les identifiants patient restent des références vers G4, propriétaire du DPI.

## Démarrage local

Prérequis : JDK 17. Depuis la racine du dépôt :

```powershell
.\api-gateway\mvnw.cmd -f ms-health-data-exchange\p1-portal\pom.xml spring-boot:run
```

Le service est accessible sur `http://localhost:8013`. Le lancement direct utilise une base H2 en mémoire. Pour tester avec persistance MySQL, lancer `docker compose up -d --build mysql ms-health-data-exchange`. En mode local, choisir un compte de démonstration :

Pour Compose, créez d'abord le fichier `.env` racine à partir de `.env.example`; Compose référence également les paramètres du service OMOP, même si vous ne démarrez que MySQL et G5.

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

Par défaut, le mode démo laisse la demande en attente et interdit l'accès documentaire. Pour démontrer explicitement des scénarios fictifs, `APP_EXCHANGE_MOCK_DECISION` accepte `AUTHORIZED`, `REJECTED` ou `EXPIRED`; cette décision configurée n'est utilisée que par `APP_AUTH_MODE=mock`. Après une autorisation fictive, le connecteur retourne un texte fictif sans contenu clinique réel. En mode G4 réel, la demande reste en attente et G4 applique sa matrice de permissions au moment où le document est lu; un refus G4 fait passer la demande à « refusée ». Aucun endpoint d'autorisation préalable ni registre de consentement clinique n'est simulé.

Les demandes en attente expirent automatiquement après 72 heures par défaut (`APP_EXCHANGE_EXPIRY_HOURS`); ce délai est une proposition technique, à confirmer par les responsables métier. Le balayage se fait chaque minute (`APP_EXCHANGE_EXPIRY_CHECK_MS`). Seules les demandes en attente d'autorisation expirent automatiquement; aucune durée d'autorisation des documents n'est définie.

L'identité locale G5 utilise `uid` comme clé du médecin et conserve `inpe` comme identifiant professionnel. Les rôles proviennent de la liste G1 `roles`; l'établissement actif est lu dans `etablissement_actif` et doit appartenir à `etablissements`. En mode OIDC, l'en-tête fourni par le navigateur ne peut pas remplacer l'établissement signé dans le jeton.

Le parcours navigateur G1 utilise Authorization Code + PKCE. Configurez `G1_CLIENT_ID`, `G1_CLIENT_SECRET` et `G1_REDIRECT_URI`; en local, enregistrez exactement `http://localhost:8013/oauth2/callback` dans le client G1 (variable G1 `DEV_CLIENT_REDIRECT_URI`). Le secret reste côté serveur. `G1_AUTHORIZATION_ENDPOINT` est l'URL de navigateur (par défaut le port 8001 en lancement direct; via Compose, le gateway `localhost:8080`), tandis que `G1_TOKEN_ENDPOINT` et `G1_JWKS_URI` doivent être joignables depuis le backend. `G1_ISSUER_URI` doit correspondre exactement au `iss` signé par G1 (par défaut `http://localhost:8001`). Si plusieurs établissements sont affectés, le professionnel indique l'identifiant transmis comme `etablissement_id` à G1. G5 valide ensuite localement la signature RS256, l'issuer et l'audience `platform-api`.

G4 documente maintenant le préfixe `/fhir/v1/mdp` et les routes patient, `$everything`, Encounter, MedicationRequest, DocumentReference et `/files/{storage_key}`. Le client transmet le jeton utilisateur G1, récupère les DocumentReference, vérifie l'établissement source via l'Encounter, puis relaie les octets du document à travers G5. La `storage_key` n'est jamais envoyée au navigateur. Toutefois, G4 a indiqué que **toutes les routes GET sont encore en cours d'implémentation**; ce parcours réel ne peut donc pas encore être vérifié contre S4. Le contexte machine (patient, médecin, établissement, motif) reste aussi à convenir avec G4; G5 ne fabrique pas d'en-tête non documenté.

Le lancement direct utilise H2 en mémoire. Compose connecte le service à MySQL `exchange_db` et applique le schéma initial. Le script d'initialisation MySQL ne se rejoue pas si le volume `mysql_data` existe déjà; le démarrage du service met à niveau les colonnes P2 manquantes de la table d'échange.

## Authentification G1 et DPI G4

Par défaut, `APP_AUTH_MODE=mock` active uniquement les comptes fictifs. En mode réel, `APP_AUTH_MODE=oidc` valide les jetons RS256 G1 à l'aide du JWKS, de `iss`, `exp`/`nbf` et de `aud=platform-api`; le login navigateur PKCE est activé quand le client et son secret sont configurés.

Par défaut, `APP_G4_MODE=mock`. `APP_G4_MODE=fhir` utilise les routes confirmées par S4 sous `${G4_BASE_URL}` (par défaut `http://localhost:8080/fhir/v1/mdp`) : `GET /Patient?identifier={ins}`, `GET /Patient/{patientId}/$everything`, `GET /Encounter?patient={patientId}`, `GET /MedicationRequest?patient={patientId}&status=active`, `GET /DocumentReference?patient={patientId}&type={code}` et `GET /files/{storage_key}`. Il transmet le jeton utilisateur G1. Le mode FHIR exige `APP_AUTH_MODE=oidc`, `G1_ISSUER_URI`, `G1_AUDIENCE` et une liste réelle d'établissements sources dans `APP_EXCHANGE_HOSPITAL_IDS`.

## Tests

```powershell
.\api-gateway\mvnw.cmd -f ms-health-data-exchange\p1-portal\pom.xml test
```

Pour le parcours manuel P2 dans IntelliJ, ouvrir `requests/p2-exchange-test.http`. Par défaut, la demande reste en attente et l'accès documentaire doit retourner `403`. Pour le parcours complet fictif, définir `APP_EXCHANGE_MOCK_DECISION=AUTHORIZED` dans la configuration de lancement IntelliJ, redémarrer et rejouer les requêtes.

Pour tester le parcours d'authentification G1 en local, configurer le client G1 avec la redirection `http://localhost:8013/oauth2/callback`, démarrer G1 et sa base, puis renseigner les paramètres `G1_*` du `.env` ou de la configuration IntelliJ. L'intégration réelle G4 ne sera testable qu'après le déploiement des routes GET côté S4.
