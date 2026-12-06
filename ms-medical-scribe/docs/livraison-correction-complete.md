# Livraison — Medical Scribe — 5 décembre 2026

## Périmètre et diagnostic vérifié

Travail limité à ms-medical-scribe. Aucun nouveau frontend, aucune table patient, aucune suppression de données, aucun commit/push. React est intégré dans frontend-integration ; la prévisualisation existante compile le même composant sous target/local-preview. Le dépôt ne fournit pas de shell G5 complet avec sidebar : aucun shell concurrent n'a été créé. Les anciennes classes directement sous client/controller/service sont des suppressions déjà présentes ; le code exécuté est sous src/main/java. Elles n'ont pas été recréées.

L'audit couvre React, les routes REST, le hook MediaRecorder, les clients Groq, DTO, JPA/Flyway, sauvegarde, reformulation, PDF, validation, accès et G4. Les fonctionnalités déjà présentes ont été conservées et retestées.

Causes distinguées :

- Audio : les anciennes commandes simultanées confondaient pause et arrêt. Le hook actuel possède déjà les états idle/requesting_permission/recording/paused/stopped/uploading/transcribing/transcribed/error, compte le temps hors pause et vérifie Blob, MIME et durée. Le panneau n'affiche que les commandes applicables. Tests de permissions, reprise, arrêt définitif, audio vide et nettoyage conservés. Le matériel microphone de l'utilisateur n'a pas été testé physiquement pendant cette livraison.
- Rubriques : le contrat actuel est constitué de neuf champs snake_case communs à Groq, REST, React, MySQL et PDF. Aucun défaut de mapping n'a été reproduit sur ce contrat actuel. Les noms camelCase demandés n'étaient pas explicitement acceptés : neuf aliases et un mapping de rubrique ont été ajoutés, sans modifier les données existantes. Le prompt précise désormais où placer constantes, chronologie, antécédents, hypothèses, prise en charge et suivi. Les réponses LLM absentes, tronquées, vides, incomplètes ou hors schéma sont rejetées ; aucune réponse fictive ne remplace une erreur.
- Authentification : le 401 enregistré dans l'ancienne session était réaffiché comme une erreur actuelle. Le dernier essai enregistré est maintenant présenté comme tel. Le diagnostic fourni par l'utilisateur avait obtenu 200 directement et en Java. Cette livraison a confirmé des appels réels réussis avec le serveur actif ; il serait donc incorrect d'attribuer maintenant le problème à une clé nécessairement invalide.
- Reformulation : radio unique et dropdown redondant ; le backend ne recevait qu'un style. Correction en options multiples, portée fixe, texte courant visible, contrôle des contradictions, instructions combinées dans un appel et sauvegarde explicite après acceptation.
- Compatibilité déploiement : l'ancien backend ignore les nouvelles propriétés JSON. L'interface exige donc features.rewriteMultipleOptions avant d'ouvrir le nouveau panneau et demande un redémarrage si nécessaire.

## Parcours et actions

1. Consultation autorisée → dictée, pause/reprise, terminer, écouter, transcrire ; relecture et sauvegarde du texte corrigé.
2. Génération du brouillon → éditeur documentaire, consultation/SOAP, transcription secondaire repliable, modifications manuelles, reformulation rubrique/document, comparaison, application, enregistrement explicite avec contrôle de version.
3. Aperçu, confirmation de relecture, validation humaine ; PDF de la version sauvegardée. Une modification d'une version validée passe par une nouvelle révision.

Les listes récentes, filtres et recherches proviennent du backend. Les UUID et échéances techniques ne sont pas affichés dans l'éditeur. L'historique contient uniquement actions, dates et médecin ; jamais de contenu clinique.

La reformulation n'enregistre rien lors de la génération. Le refus conserve le texte. L'application modifie uniquement l'éditeur et marque les modifications non enregistrées. Au prochain enregistrement, X-Scribe-Reformulation-Accepted: true produit l'événement REFORMULATION_ACCEPTED. Ce marqueur exprime l'action déclarée par le client ; il ne constitue pas une preuve cryptographique de provenance IA. Les versions validées restent verrouillées côté serveur.

## Contrat JSON compatible

Le format de sortie et de stockage existant est maintenu pour éviter une rupture des sessions déjà sauvegardées. Les noms métier camelCase sont acceptés en entrée et traduits explicitement :

| Nom métier accepté | Champ canonique stocké/renvoyé |
| --- | --- |
| motifConsultation | motif_consultation |
| histoireMaladie | histoire_clinique |
| antecedentsAllergies | antecedents_allergies |
| examenClinique | examen_observations |
| examensComplementaires | examens_complementaires |
| evaluationDiagnostic | evaluation_diagnostic |
| priseEnCharge | traitement_conduite |
| recommandationsSuivi | recommandations_suivi |
| conclusionClinique | conclusion_clinique |

Toutes les sorties ont neuf chaînes non vides ; absence honnête : « Non précisé ». Les anciennes entrées motif/observations/evaluation/plan restent compatibles.

POST /api/v1/scribe/jobs/{id}/reformulate conserve la route et currentDraft existants :

```json
{
  "currentDraft": {
    "motif_consultation": "Toux sèche — scénario fictif",
    "histoire_clinique": "Depuis trois jours — scénario fictif",
    "antecedents_allergies": "Non précisé",
    "examen_observations": "Non précisé",
    "examens_complementaires": "Non précisé",
    "evaluation_diagnostic": "Non précisé",
    "traitement_conduite": "Non précisé",
    "recommandations_suivi": "Non précisé",
    "conclusion_clinique": "Non précisé"
  },
  "scope": "SECTION",
  "section": "histoireMaladie",
  "options": ["IMPROVE_WRITING", "FIX_TERMINOLOGY_GRAMMAR"]
}
```

Pour l'ensemble : scope FULL_REPORT, section null/absente. Options : IMPROVE_WRITING, MAKE_CONCISE, EXPAND_WORDING, FIX_TERMINOLOGY_GRAMMAR. Une ou plusieurs options ; zéro, valeurs inconnues, doublons et MAKE_CONCISE + EXPAND_WORDING sont refusés. L'interface conserve les autres cases cochées lorsque les intentions de longueur sont contradictoires. L'ancien champ style reste accepté pour les anciens clients sans liste options.

Le client Groq combine les instructions choisies. Le brouillon du médecin est prioritaire sur une ancienne transcription contradictoire. Les rubriques non ciblées et les absences explicitement indiquées sont conservées côté serveur. Le schéma strict contrôle le format, pas la véracité médicale : relecture humaine obligatoire ; aucune garantie automatique complète contre les hallucinations n'est annoncée.

## Modèles et PDF

Consultation : identité, établissement/service, référence/date, rubriques cliniques, statut et validation backend. SOAP : mêmes faits regroupés en Subjectif/Objectif/Évaluation/Plan, sans nouvelle génération clinique lors d'un changement de présentation.

PDFBox 3.0.8 déjà présent : A4, police embarquée, accents, marges, paragraphes, pagination, documents longs, statut BROUILLON NON VALIDÉ ou COMPTE RENDU VALIDÉ. Médecin/date issus du backend seulement. Export authentifié, no-store, version enregistrée, jamais de publication implicite. PDFBox relève de la licence Apache 2.0 ; aucune nouvelle bibliothèque PDF n'a été ajoutée.

## Tests réellement exécutés

- Maven : 67 tests, zéro échec (26 clients Groq, 37 workflow REST/persistance de test/PDF/validation/G4, 4 politique de données).
- Vitest : 36 tests, zéro échec, comprenant transitions audio, erreurs, nouvelle portée, cases multiples, contradiction, zéro option, conservation du texte, application et enregistrement.
- Chrome headless : panneau inspecté sur le frontend 5173, quatre checkboxes de 16 px, aucun dropdown de rubrique. Capture target/rewrite-checkboxes.png. Pour ce contrôle visuel uniquement, la capacité de reformulation multiple était injectée dans la réponse de configuration du navigateur ; aucun appel fournisseur ni sauvegarde. Ce contrôle n'est pas un essai réel de la nouvelle route déployée.
- Build du même frontend : réussi et bundle 5173 reconstruit.
- Cas fictif de référence : WAV synthétisé localement en français à partir de docs/dictee-reference-fictive.txt. Nouveau job 6ba2608e-e704-4c1f-b487-6a7a3b704d04 : Whisper réel réussi, structuration réelle réussie, neuf rubriques, rechargement base réussi. Aucun document validé ni publié. Résultat fictif inspecté dans target/reference-real-result.json.
- Vérification du résultat réel : toux sèche, 38,1 °C, 120/80 mmHg, 84 bpm, 98 %, absence de dyspnée/douleur thoracique, allergies non vérifiées, hypothèse virale, absence d'examen complémentaire, repos/hydratation/traitement symptomatique non spécifié et suivi 48–72 h conservés ; aucun nom de médicament ajouté. La transcription comportait « Patience stable » au lieu de « Patient stable » : ceci confirme la nécessité de relire Whisper. Le modèle a reformulé ce passage dans le brouillon.
- Reformulation réelle sur ce même cas via le contrat ancien encore actif : HTTP 200, neuf rubriques, proposition conservée dans target/reference-real-legacy-rewrite.json, aucun remplacement enregistré.
- Le serveur actif n'annonce pas encore rewriteMultipleOptions : le script réel s'arrête honnêtement à cette étape avec RESTART_BACKEND_FOR_MULTI_OPTIONS. Le nouveau contrat multi-options est testé automatiquement mais son exécution réelle après déploiement reste à vérifier.
- Les tests backend utilisent H2 pour l'isolation ; l'essai réel ci-dessus utilise le serveur et la base locale existants. Pas de nouvelle migration ni modification de schéma pendant cette livraison.
- Les autres microservices n'ont pas été modifiés ; aucun frontend G5 global disponible n'a permis une recette de tous les autres écrans. Ne pas assimiler absence de modification à une recette complète des autres modules.

## Démarrage et configuration

Depuis ms-medical-scribe, terminal backend :

```powershell
.\docs\start-local.ps1 -AiMode real
```

MySQL root par Entrée, mot de passe local masqué, clé Groq saisie masquée uniquement. GROQ_API_KEY reste côté backend. Le lanceur normalise espaces externes, guillemets et Bearer, vérifie la connexion avec Java avant de remplacer le serveur existant, puis transmet cette même variable d'environnement. Aucun secret n'est sauvegardé. Le refus de vérification conserve l'ancien serveur.

Terminal frontend, seulement si 5173 ne répond plus :

```powershell
.\docs\start-preview.ps1
```

URL : http://127.0.0.1:5173 ; Ctrl+F5 après reconstruction. Après redémarrage backend, la nouvelle capacité permet la reformulation multiple. Le cas réel déjà créé peut être ouvert à http://127.0.0.1:5173/?scribeJob=6ba2608e-e704-4c1f-b487-6a7a3b704d04.

Pour reprendre la recette réelle depuis le WAV fictif déjà généré :

```powershell
node .\docs\test-real-workflow.cjs
```

Ce script crée une nouvelle session fictive, vérifie STT/génération/rechargement/reformulation partielle multiple/enregistrement/PDF. Il ne valide jamais médicalement et ne publie jamais. Il nécessite target/reference-fictive.wav, artefact de ce poste ; ce fichier n'est pas un enregistrement patient.

## Simulations et limites exactes

- G4 : client mock, aucun endpoint officiel inventé, aucune écriture DPI réelle. Les échecs simulés et l'idempotence sont testés ; une confirmation réelle G4 reste nécessaire pour tout statut de publication réelle.
- G1 : identité locale fictive, catalogue local fictif pour les essais ; intégration centrale et droits réels consultation/établissement attendent les contrats G1/G4. Hors profils autorisés, l'accès est refusé.
- Mode mock : transcription/structuration factices explicitement étiquetées ; ce mode n'a pas été utilisé pour présenter les essais Groq réels ci-dessus.
- Hospital Discharge : handoff prévu, pas de double publication ; intégration au frontend global non disponible ici.
- Politique externe : données fictives seulement, attestation explicite, audio temporaire, pas de données cliniques en localStorage ni logs de contenu. Ce module n'est pas déclaré prêt pour des patients réels.
- La reformulation à plusieurs options nécessite le redémarrage de la JVM active, dont la clé est détenue dans le terminal utilisateur. Elle n'a pas été extraite ni réutilisée depuis le chat pour forcer ce redémarrage.

## Fichiers de cette livraison

Backend :

- src/main/java/com/g5/scribe/dto/RewriteOption.java (nouveau)
- src/main/java/com/g5/scribe/dto/ReportFieldMapping.java (nouveau)
- src/main/java/com/g5/scribe/dto/ReformulationRequest.java
- src/main/java/com/g5/scribe/dto/ClinicalReport.java
- src/main/java/com/g5/scribe/client/ClinicalStructuringClient.java
- src/main/java/com/g5/scribe/client/real/GroqClinicalStructuringClient.java
- src/main/java/com/g5/scribe/client/mock/MockClinicalStructuringClient.java
- src/main/java/com/g5/scribe/service/ClinicalReportService.java
- src/main/java/com/g5/scribe/service/MedicalScribeService.java
- src/main/java/com/g5/scribe/controller/MedicalScribeController.java
- src/main/java/com/g5/scribe/controller/ScribeContextController.java
- src/test/java/com/g5/scribe/GroqClientsTest.java
- src/test/java/com/g5/scribe/MedicalScribeWorkflowTest.java

Frontend : frontend-integration/ReformulationPanel.jsx, MedicalScribe.jsx, medical-scribe.css, tests/MedicalScribe.test.jsx.

Documentation : docs/livraison-correction-complete.md, docs/dictee-reference-fictive.txt, docs/test-real-workflow.cjs, lien ajouté au README. Les captures/scripts de diagnostic et les résultats fictifs sont sous target, hors code de production.

## Références techniques vérifiées

- Groq Structured Outputs : https://console.groq.com/docs/structured-outputs — champs requis et additionalProperties false ; un schéma valide ne garantit pas les faits médicaux.
- PDFBox : https://pdfbox.apache.org/3.0/dependencies.html
- Licence Apache : https://www.apache.org/licenses/LICENSE-2.0