# Consignes de sortie et suivi médical — étape 10

Le service `DischargeInstructionsService` utilise le contexte du séjour et les contrôles d'accès médicaux existants, ainsi que le stockage partagé `ReportDraftStore`. Le contrat G4 disponible ne permet pas de gérer de vrais brouillons de consignes : `LocalReportDraftStore` conserve donc le contenu uniquement en mémoire avec le profil `local`, exclu avec `mysql`, `prod` ou `production`. Les données disparaissent au redémarrage. Hors local, le stockage est indisponible et répond 503 ; aucune publication DPI n'est simulée. Aucun contenu clinique n'est ajouté au schéma SQL ni aux événements.

Les opérations locales sont sérialisées par l'instance, avec verrouillage du workflow en base pendant l'écriture et restauration du contenu mémoire si la transaction échoue. Ce mécanisme ne constitue pas une transaction distribuée ni une persistance durable. Le stockage réel, la concurrence entre instances, la reprise après incident et la publication restent à décider avec G4.

## Contenu et validation

Le patient et le séjour proviennent du contexte G4 et sont affichés en lecture seule. Le brouillon peut contenir recommandations générales, activité, alimentation, soins à domicile, précautions, signes d'alerte et conduite à tenir. Le médecin sélectionne explicitement si un suivi spécifique est nécessaire ; ce choix ne constitue pas une prise de rendez-vous.

La complétion exige les consignes générales, les signes d'alerte, la conduite à tenir et la décision de suivi. Si le suivi est nécessaire, la spécialité et une date indicative ou des modalités sont exigées. La date ne peut pas précéder l'admission ou la date courante UTC. Si aucun suivi n'est nécessaire, une justification est obligatoire et les champs de suivi ne peuvent pas contenir de données contradictoires. Le formulaire efface les champs devenus inactifs dans la requête ; aucune recommandation n'est générée automatiquement. Les délais sont en texte libre et leur compatibilité exacte avec une date n'est pas automatiquement interprétée.

Un brouillon incomplet reste `PENDING`. La complétion met uniquement `INSTRUCTIONS` à `COMPLETED`, avec date et acteur. Modifier un document terminé remet l'étape à `PENDING` et efface ses métadonnées de complétion ; une nouvelle complétion est nécessaire. Une absence de suivi spécifique ne rend jamais les consignes `NOT_APPLICABLE`. Le workflow global, les autres étapes et `medicalValidatedAt` ne sont pas modifiés. Une complétion répétée ne crée pas d'événement supplémentaire.

Les événements `INSTRUCTIONS_DRAFT_SAVED`, `INSTRUCTIONS_REOPENED` et `INSTRUCTIONS_COMPLETED` ne contiennent que des métadonnées techniques. Les requêtes exigent le médecin authentifié, son établissement actif et l'association du médecin au séjour ; le dossier doit encore être modifiable. Aucun identifiant d'acteur ou d'établissement fourni dans le corps n'est utilisé.

## API

- `GET /api/v1/discharge/{id}/instructions` : contexte, contenu éventuel, `draftExists`, `completed`, `editable`, `updatedAt`.
- `PUT /api/v1/discharge/{id}/instructions` : sauvegarde ou modifie le brouillon.
- `POST /api/v1/discharge/{id}/instructions/complete` : valide et termine le brouillon enregistré.

Exemple de corps PUT, uniquement fictif :

```json
{"generalRecommendations":"Consignes fictives","activityRecommendations":"Repos fictif","dietaryRecommendations":"","homeCare":"","precautions":"","warningSigns":"Alerte fictive","complicationAction":"Contacter le service fictif","followUpRequired":true,"followUpDepartment":"Service fictif","followUpProvider":"","followUpDate":null,"followUpInstructions":"Dans deux semaines","followUpExaminations":"","additionalInstructions":"","noFollowUpJustification":""}
```

Pour l'absence de suivi, utiliser `"followUpRequired":false`, renseigner `noFollowUpJustification` et laisser vides les champs de suivi. Les réponses sont 200 en cas de succès, 400 pour des données invalides, incohérentes ou incomplètes, 401 sans identité, 403 pour un accès interdit, 404 pour un dossier absent, 409 pour un dossier non modifiable et 503 si la dépendance de stockage ou G4 est indisponible.

## Exécution et tests

Depuis la racine dans deux terminaux PowerShell :

```powershell
cd ms-hospital-discharge
mvn spring-boot:run "-Dspring-boot.run.profiles=local"
```

```powershell
cd ms-health-data-exchange/p1-portal
node src/test/discharge/static-demo-server.js
```

Ouvrir `http://127.0.0.1:4173/?dischargeMode=local`, créer `ENC-001` et ouvrir les consignes. La suite backend est lancée avec `mvn test`. Le test navigateur `node --test src/test/discharge/discharge-local-browser.test.js` utilise un backend local ; avec `$env:DISCHARGE_TEST_PORT='18014'`, il cible une instance de test isolée via une redirection limitée au navigateur automatisé.

Les tests ciblés couvrent les deux choix de suivi, les validations, la réouverture, les autorisations, l'idempotence et l'échec d'écriture du stockage. Le parcours navigateur couvre également la progression et la non-régression du compte rendu et de l'ordonnance. Les tests ne démontrent ni la sécurité d'une intégration G1 réelle, ni une intégration G4, ni MySQL ; une simulation de concurrence multi-instance n'a pas été réalisée.

Résultats locaux : `mvn test` réussit avec 71 tests, sans échec ; deux appels de complétion simultanés dans une même instance aboutissent à un seul événement. Le test navigateur H2 isolé réussit pour le suivi nécessaire et le suivi non nécessaire, ainsi que pour les progressions à 50 % et 75 % et la réouverture à 50 %. Trois tests JavaScript de non-régression du mode démonstration réussissent également. La délégation entre médecins et une panne distante G4 réelle n'ont pas été vérifiées de bout en bout.
