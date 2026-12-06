# Checklist médicale — étape 11

`DischargeChecklistService.evaluate(id)` calcule une vue sans modifier les étapes ou créer d'événement. Il vérifie l'identité médecin, l'établissement et le médecin du workflow, puis le séjour G4 associé et les quatre étapes. Il lit le stockage temporaire et réutilise les règles de complétion des trois services documentaires ; il ne renvoie aucun contenu clinique. Le verrou de lecture du workflow synchronise l'évaluation locale avec les écritures documentaires. L'étape 12 devra réutiliser cette évaluation et revérifier les conditions au moment de la validation, sans supposer qu'un résultat ancien reste valide.

## Contrats

`GET /api/v1/discharge/{id}/checklist` répond 200 même si la préparation est incomplète ou une dépendance indisponible ; le détail figure dans `prerequisites` et `blockingReasons`. L'authentification manquante donne 401, l'accès interdit 403, le workflow absent 404. Chaque prérequis contient son type, libellé, statut persistant, résultat (`SATISFIED`, `PENDING`, `MISSING`, `INCONSISTENT`, `UNAVAILABLE`), indicateur `satisfied`, raison, indication `editable` et présence de brouillon lorsqu'elle est vérifiable. La réponse comprend également `dischargeId`, `workflowStatus`, `progressPercentage`, `totalSteps`, `satisfiedSteps`, `readyForMedicalDecision`, `blocked` et `checkedAt`.

Exemple de structure, abrégée :

```json
{"dischargeId":4,"workflowStatus":"PREPARING","progressPercentage":75,"totalSteps":4,"satisfiedSteps":3,"readyForMedicalDecision":true,"blocked":false,"prerequisites":[{"stepType":"MEDICAL_DECISION","label":"Décision médicale","stepStatus":"PENDING","result":"PENDING","satisfied":false,"reason":"À préparer.","editable":false,"draftExists":null}],"blockingReasons":[],"checkedAt":"2026-12-06T12:00:00Z"}
```

La réponse complète comprend toujours les quatre prérequis. Chaque statut `COMPLETED` compte pour 25 %, ainsi que `PRESCRIPTION=NOT_APPLICABLE`. Une étape manquante, dupliquée ou avec un statut non autorisé rend le pourcentage indéterminé. Le pourcentage est un calcul sur les statuts, pas une preuve que les documents sont disponibles. `readyForMedicalDecision` exige les trois documents vérifiés, un séjour admissible et un workflow encore modifiable ; la décision médicale en attente n'est pas exigée. Aucun transfert ou validation finale n'a lieu.

Depuis l'étape 12, la validation finale locale réutilise cette évaluation sous le verrou du workflow ; voir [DISCHARGE_MEDICAL_VALIDATION.md](DISCHARGE_MEDICAL_VALIDATION.md). La consultation de la checklist elle-même ne valide toujours rien.

Une étape normalement en attente génère une raison `REPORT_INCOMPLETE`, `PRESCRIPTION_INCOMPLETE` ou `INSTRUCTIONS_INCOMPLETE`, mais ne rend pas le dossier `blocked`. Un blocage réel correspond à une incohérence, une étape ou un document terminé manquant, une dépendance non vérifiable ou un séjour inadmissible : codes possibles `STEP_STRUCTURE_INVALID`, `STEP_METADATA_INCONSISTENT`, `WORKFLOW_STATUS_INCONSISTENT`, `DECISION_INCONSISTENT`, `REQUIRED_DOCUMENT_MISSING`, `DOCUMENT_INCONSISTENT`, `DOCUMENT_STORAGE_UNAVAILABLE`, `ENCOUNTER_INCONSISTENT`, `ENCOUNTER_NOT_FOUND`, `ENCOUNTER_NOT_ACTIVE`, `ENCOUNTER_NOT_ELIGIBLE`, `G4_UNAVAILABLE`, `G4_CONTEXT_UNAVAILABLE`. `WORKFLOW_NOT_EDITABLE` indique un dossier qui ne peut plus être préparé, sans le classer automatiquement comme anomalie. La règle de séjour actif ne s'applique qu'aux dossiers modifiables. Pour les consignes déjà complétées, la date de suivi est évaluée à la date de complétion, afin qu'une date écoulée ne rende pas rétroactivement invalide un document déjà vérifié.

`GET /api/v1/discharge/my/summary?page=0&size=20` fournit une page de workflows du médecin accompagnés d'une synthèse calculée en lot à partir des seules étapes : progression, libellés manquants et éventuelle anomalie structurelle. `verificationComplete=false` rappelle que G4 et les documents ne sont pas contrôlés sur la liste. La valeur `blocked=null` signifie non vérifié, et le compteur de dossiers bloqués n'est pas présenté comme complet. L'interface recharge la checklist à chaque retour au détail, sans polling ; une erreur d'appel affiche un état non vérifié plutôt qu'une réussite fictive. Le mode `mock` reste une simulation distincte.

## Limites et tests

Les documents locaux disparaissent au redémarrage ; les statuts H2 disparaissent également avec le profil local. Aucun stockage G4 réel n'est intégré ; si un document ne peut être vérifié, l'éligibilité est refusée. Les contrats G1/G4, les délégations médicales, la concurrence entre instances et MySQL restent à confirmer. La checklist ne remplace pas le jugement clinique.

Depuis la racine, lancer le backend avec `cd ms-hospital-discharge` puis `mvn spring-boot:run "-Dspring-boot.run.profiles=local"`. Dans un autre terminal, lancer `cd ms-health-data-exchange/p1-portal` puis `node src/test/discharge/static-demo-server.js` et ouvrir `http://127.0.0.1:4173/?dischargeMode=local`. Les tests backend utilisent `mvn test` ; le parcours navigateur utilise `node --test src/test/discharge/discharge-local-browser.test.js` et peut cibler une instance H2 isolée avec `$env:DISCHARGE_TEST_PORT='18014'`.

Résultats locaux : `mvn test` réussit avec 77 tests ; le parcours navigateur H2 isolé vérifie notamment 0 %, 25 %, 50 %, 75 %, la réouverture, l'ordonnance non applicable et l'erreur de consultation simulée. Trois tests JavaScript du mode existant passent. Le test HTTP vérifie l'isolation d'établissement, la réceptionniste et l'absence d'effet de bord ; les cas G4 indisponible et d'étapes incohérentes sont testés avec des mocks. Un refus G1 réel, une panne G4 réseau réelle et la concurrence multi-instance ne sont pas validés.
