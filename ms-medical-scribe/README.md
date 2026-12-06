Modèle fourni et qualité IA : [corrections, tests et limites](docs/modele-et-qualite-ia.md).

PDF institutionnel : [présentation, configuration et vérifications](docs/pdf-institutionnel.md).

Bilan actualisé : [corrections, contrats, résultats réels et limites](docs/livraison-correction-complete.md).

# AI Medical Scribe — G5

Documentation clinique : dictee et transcription, redaction/correction, verification/finalisation. Module existant conserve : Java release 21, Spring Boot 3.5.16, React, Spring Data JPA, Flyway, Groq et PDFBox 3.0.8.

Interface locale : http://127.0.0.1:5173 ; backend : http://127.0.0.1:8015. Aucun autre microservice modifie, aucune nouvelle application, aucun commit/push automatique.

## Bilan actuel

Voir [refonte professionnelle et diagnostic](docs/refonte-professionnelle.md), [fichiers](docs/fichiers.md) et [verification](docs/verification.md).

61 tests backend et 31 tests frontend passent. Chrome verifie le vrai MediaRecorder avec microphone simule, le lecteur visible, les parcours documentaires et le rendu ordinateur/tablette. Les PDF Consultation et SOAP sont generes et inspectes.

Le test live de cette evolution est bloque : le backend actif recoit un refus d'authentification/permissions Groq, y compris sur POST reformulate. Aucun nouveau succes reel n'est annonce. Utiliser une cle privee valide et les permissions du modele, puis redemarrer le backend pour charger cette version. Ne jamais reutiliser une cle exposee ni la copier dans le chat ou dans Git.

## Demarrer

Prealables : Java 21 recommande, MySQL 8 cible, Node et acces Maven Central au premier lancement. Le poste utilise JDK 25 (compilation release 21) et XAMPP MariaDB 10.4.32 ; le parcours teste sur cette base ne certifie pas MySQL 8.

```powershell
cd C:\Users\user\Desktop\smart-health\Smart-Health-Nation-Microservices\ms-medical-scribe
# Si un service MySQL 8 est installe :
Get-Service *mysql*
Start-Service MySQL80
# Pour XAMPP : demarrer son module MySQL dans son panneau de controle.
# Console XAMPP si necessaire :
& 'C:\xampp\mysql\bin\mysql.exe' -u root -p
```

Dans la console SQL, si la base n'existe pas :

```sql
CREATE DATABASE IF NOT EXISTS scribe_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
```

Backend en mode Groq reel :

```powershell
.\docs\start-local.ps1 -AiMode real
```

Le lanceur accepte Entree pour root XAMPP, demande le mot de passe (Entree si vide), puis une cle Groq privee dans une invite masquee. La cle reste dans GROQ_API_KEY pour le backend ; jamais dans React ou un fichier. Le script redemarre uniquement Medical Scribe identifie sur 8015. Attendre Started MedicalScribeApplication et garder la console ouverte.

Mode simule explicite pour developpement sans fournisseur :

```powershell
.\docs\start-local.ps1 -AiMode mock
```

Apercu, dans une autre console si le port 5173 n'est pas deja actif :

```powershell
.\docs\start-preview.ps1
```

Recharger l'interface apres mise a jour (Ctrl+F5). L'apercu compile les memes composants existants ; dependances et bundles dans target/local-preview ignore par Git, sans nouveau package.json. Le frontend commun n'est pas present : [procedure d'integration](frontend-integration/README.md).

## Configuration backend

| Variable | Valeur / usage |
|---|---|
| SCRIBE_DB_URL | jdbc:mysql://localhost:3306/scribe_db par defaut |
| SCRIBE_DB_USER / SCRIBE_DB_PASSWORD | Compte local ; mot de passe vide supporte pour XAMPP |
| SPRING_PROFILES_ACTIVE | local : identite fictive et bind 127.0.0.1 ; aucun profil local active par defaut |
| SCRIBE_AI_MODE | mock (defaut) ou real, sans fallback automatique |
| GROQ_API_KEY | Cle backend privee obligatoire en real |
| GROQ_BASE_URL | https://api.groq.com/openai/v1 |
| GROQ_SPEECH_MODEL | whisper-large-v3 |
| GROQ_REPORT_MODEL | openai/gpt-oss-120b |
| GROQ_TIMEOUT_SECONDS | 60 par tentative, borne 1..120 |
| GROQ_MAX_ATTEMPTS | 2, borne 1..3 ; reseau/429/5xx uniquement |
| GROQ_BACKOFF_MILLIS | 500, borne 0..5000 |
| SCRIBE_MAX_AUDIO_BYTES | 20971520 maximum |
| SCRIBE_MAX_AUDIO_SECONDS | 1800 maximum |
| SCRIBE_MOCK_G4_FAILURE | false ; true simule une panne G4 |

Sans cle en mode real, demarrage refuse. Une erreur de cle/format ne declenche pas de retry automatique. Une erreur IA ne remplace jamais le resultat par un texte mock. L'interface n'affiche pas de pourcentage de progression invente.

## Architecture et donnees

Controllers -> MedicalScribeService transactionnel -> TranscriptionService / ClinicalReportService -> ports existants -> clients mock ou Groq reels. PdfReportService utilise ReportPresentationService pour les deux presentations. Les identifiants INS/consultation ne sont pas ajoutes aux requetes LLM : seul le texte necessaire est transmis.

Deux tables seulement : scribe_jobs et scribe_drafts. V1 cree le schema ; V2 ajoute les metadonnees du workflow ; V3 ajoute le modele du document et l'horodatage de confirmation des donnees fictives. Migration additive, aucune recreation. Hibernate ddl-auto=validate ; baseline Flyway desactive. Une base preexistante sans historique doit etre examinee avant toute adoption d'un baseline.

Le contenu temporaire expire apres 24 h par defaut (scribe.draft-ttl-hours). Il est masque et bloque a expiration ; une tache horaire purge jusqu'a 100 sessions par passage. Les references et metadonnees d'audit restent conservees : politique finale a definir. Aucun audio entrant persiste ; le Blob reste seulement dans la memoire du navigateur jusqu'au changement de session/fermeture. La retention fournisseur est une question contractuelle distincte.

Le backend verifie medecin/proprietaire et consultation/etablissement dans le catalogue fictif local. Le contrat JWT G1 reste absent : aucune structure de token ni scope n'est invente. Hors local, pas d'identite fictive par defaut ; local+prod/production est refuse. Les receptionnistes ne peuvent pas modifier/valider/exporter les documents medicaux.

ExternalAiDataPolicy bloque les donnees classees reelles et les environnements non autorises ; une attestation explicite de donnees fictives est enregistree avant audio/generation/reformulation reels. C'est une protection de flux et de declaration, pas une detection semantique de donnees reelles dans un audio. Aucun usage institutionnel de donnees reelles n'est active avant contrats/permissions G1, G4 et fournisseur. Aucun texte clinique ni secret journalise par le code.

## Rapports et API

Le JSON clinique conserve les six champs historiques et ajoute antecedents_allergies, conclusion_clinique et examens_complementaires. Les informations absentes restent Non precise. Le changement Consultation/SOAP ne genere pas de nouveaux faits. La validation verrouille le modele et le contenu ; une correction ulterieure exige une nouvelle revision.

Base /api/v1/scribe, acces medecin obligatoire :

| Methode / route | Usage |
|---|---|
| GET /configuration | Capacites publiques, aucun secret |
| GET /consultations | Consultations autorisees, fictives en local |
| GET /jobs?page=0&size=8&status=DRAFT_READY&q=INS | Sessions du medecin ; taille max 50 |
| POST /jobs | patientIns, encounterId, sourceWorkflow facultatif |
| GET /jobs/{id} | Session et contenu autorise |
| POST /jobs/{id}/data-use | confirmed:true pour les donnees fictives |
| POST /jobs/{id}/recording-authorization | confirmed:true avant audio |
| POST /jobs/{id}/audio | multipart audio + durationSeconds ; replaceExisting=true si remplacement confirme |
| PUT /jobs/{id}/transcription | text ; invalide le brouillon anterieur |
| POST /jobs/{id}/structure | Redaction structuree |
| GET/PUT /jobs/{id}/draft | Lecture/sauvegarde ; If-Match supporte |
| PUT /jobs/{id}/presentation | template=CONSULTATION ou SOAP, verrouille apres validation |
| POST /jobs/{id}/reformulate | currentDraft, section facultative, style=IMPROVE/CONCISE/DETAILED/TERMINOLOGY |
| GET /jobs/{id}/pdf?download=false | Vrai PDF de la version sauvegardee ; true propose le telechargement |
| POST /jobs/{id}/validate | confirmed:true ; identite/date serveur |
| POST /jobs/{id}/publish | G4 simule uniquement, apres validation |
| POST /jobs/{id}/revisions | Nouvelle version a revalider |
| GET /jobs/{id}/handoff | Payload interne de retour au parcours Hospital Discharge |

Exemples : [requests.http](docs/requests.http). Le handoff n'est pas un endpoint partenaire officiel ; le callback frontend doit etre raccorde au workflow de sortie. La publication directe est bloquee si Hospital Discharge en est responsable. Aucun double document officiel n'est annonce.

G4 reste simule : succes = PUBLICATION_SIMULATED, jamais Enregistre dans le DPI. Echec conserve le document valide ; verrou pessimiste et UUID stable assurent l'idempotence locale. Une vraie publication attend un contrat officiel, une authentification et un accuse durable cote G4.

## Tests et scenario

```powershell
.\mvnw.cmd -B -ntp test
.\docs\test-frontend.ps1
# Demonstration API avec binaire fictif, mode mock uniquement :
.\docs\demo.ps1
```

Scenario : choisir la consultation fictive, confirmer les autorisations et donnees fictives, enregistrer/pause/reprendre/terminer, ecouter/transcrire, corriger/enregistrer, rediger, choisir le modele, reformuler avec un style et comparer, accepter ou refuser, enregistrer, verifier/valider, exporter. Le PDF ne publie rien dans G4.

Les tests unitaires/integration utilisent des reponses fournisseur simulees. Le test live le plus recent est bloque par l'authentification Groq : ne pas confondre ces tests reussis avec une inference reelle reussie. JDK 21 et MySQL 8 restent a verifier sur leur runtime cible ; les verifications locales utilisent Java 25, H2 et MariaDB XAMPP.