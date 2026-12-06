# Contrats applicatifs provisoires

Les contrats médicaux ne sont pas des profils FHIR définitifs et doivent être confirmés avec G4. Depuis l'étape 8, les brouillons de compte rendu sont stockés en mémoire uniquement dans le profil local ; le stockage réel et la publication restent à définir avec G4. Voir [DISCHARGE_REPORT.md](DISCHARGE_REPORT.md). Le contenu médical officiel appartient à G4 ; `discharge_db` contient uniquement les métadonnées du workflow. `details` ne doit contenir aucune donnée clinique, et l'accès aux événements doit être autorisé.

Depuis l'étape 9, l'ordonnance et la décision de non-applicabilité utilisent également le stockage temporaire local ; les nouveaux contrats sont décrits dans [DISCHARGE_PRESCRIPTION.md](DISCHARGE_PRESCRIPTION.md). Le DTO G4 provisoire mentionné plus bas ne constitue pas le contrat REST de l'ordonnance de sortie.

Depuis l'étape 10, le contrat REST des consignes et du suivi est décrit dans [DISCHARGE_INSTRUCTIONS.md](DISCHARGE_INSTRUCTIONS.md) ; le DTO G4 provisoire mentionné plus bas ne constitue pas ce contrat.

Depuis l'étape 11, la checklist calculée et la synthèse de liste sont décrites dans [DISCHARGE_CHECKLIST.md](DISCHARGE_CHECKLIST.md).
Depuis l'étape 12, la validation médicale locale et son contrat sont décrits dans [DISCHARGE_MEDICAL_VALIDATION.md](DISCHARGE_MEDICAL_VALIDATION.md) ; la publication réelle G4 reste indisponible.

## Création de sortie

La consultation est disponible via `GET /api/v1/discharge/{id}`, `GET /api/v1/discharge/{id}/context` et `GET /api/v1/discharge/my?page=0&size=20` (taille maximale 100). Chaque opération exige le contexte médecin G1 ; les lectures sont limitées au médecin et à l'établissement actifs. Le contexte vérifie le workflow avant d'interroger G4 et ne retourne que les noms et l'INS patient, ainsi que le séjour. Les autorisations G1/G4 réelles restent à confirmer.

`POST /api/v1/discharge` utilise la route existante de la passerelle. Requête : `{"encounterId":"ENC-001"}`. Le serveur exige un JWT G1 valide avec `uid`, `inpe`, le rôle `MEDECIN`, `etablissement_actif` inclus dans `etablissements`. Les données ne proviennent pas de headers personnalisés ou du body. Le séjour G4 doit appartenir au même établissement et porter le même INPE que le médecin connecté : c'est une règle restrictive provisoire à confirmer avec G1 et G4, notamment pour les délégations. Seuls les exemples `IMP` et `in-progress`, sans date de fin, sont acceptés jusqu'à confirmation des contrats G4.

Après ces vérifications, une sortie existante entraîne un conflit, quel que soit son statut, y compris `CANCELLED` ou `COMPLETED`. Une écriture transactionnelle crée un workflow `PREPARING`, `invoiceStatus=NOT_CREATED`, quatre étapes `PENDING` et l'événement `WORKFLOW_CREATED` avec `actorId=uid`. Les dates automatiques viennent de MySQL. Les contrôles G4 sont faits avant la transaction d'écriture. La contrainte unique MySQL reste la garantie finale contre les créations concurrentes. Aucun contenu clinique n'est enregistré par cette opération.

Exemple indicatif de réponse 201 :

```json
{"workflow":{"id":1,"patientIns":"TEST-INS-001","encounterId":"ENC-001","doctorInpe":"TEST-INPE-001","hospitalId":"HOSP-001","status":"PREPARING","medicalValidatedAt":null,"createdAt":"2026-12-05T12:00:00Z","updatedAt":"2026-12-05T12:00:00Z"},"steps":[{"id":1,"stepType":"REPORT","status":"PENDING","completedAt":null,"completedBy":null,"updatedAt":"2026-12-05T12:00:00Z"},{"id":2,"stepType":"PRESCRIPTION","status":"PENDING","completedAt":null,"completedBy":null,"updatedAt":"2026-12-05T12:00:00Z"},{"id":3,"stepType":"MEDICAL_DECISION","status":"PENDING","completedAt":null,"completedBy":null,"updatedAt":"2026-12-05T12:00:00Z"},{"id":4,"stepType":"INSTRUCTIONS","status":"PENDING","completedAt":null,"completedBy":null,"updatedAt":"2026-12-05T12:00:00Z"}]}
```

Erreurs : 400 requête invalide ; 401 sans authentification ; 403 permissions insuffisantes ; 404 `G4_ENCOUNTER_NOT_FOUND` ; 409 doublon ; 422 séjour inéligible ; 502 `G4_INVALID_RESPONSE` ; 503 G4 indisponible ou client non configuré. La documentation OpenAPI locale décrit cette opération. Aucune API G4 réelle n'est intégrée à ce stade.

Les tests MySQL réels restent reportés : insertion et identifiants, quatre étapes et événement, dates et clés étrangères, contraintes d'unicité, concurrence sur un même séjour, rollback en cas d'échec des étapes ou de l'événement ; l'appel Postman et les autorisations G1 réelles restent également à tester. Les tests Mockito ne prouvent pas un rollback effectif.

## Requêtes

- `CreateDischargeRequest` : `encounterId` obligatoire, non blanc, au maximum 100 caractères. Les autres références et le statut proviendront du serveur.
- `DischargeReportRequest` : `admissionReason`, `mainDiagnosis`, `associatedDiagnoses`, `hospitalizationSummary`, `examinations`, `treatments`, `clinicalEvolution`, `dischargeCondition` sont des textes facultatifs : un brouillon incomplet est valide structurellement.
- `MedicationRequestDto` : `medicationName` obligatoire, non blanc, maximum 255 caractères ; `medicationReference`, `dosage`, `frequency`, `duration`, `route` facultatifs, maximum 255 caractères ; `instructions` facultatif, maximum 2 000 caractères. Ces bornes applicatives sont provisoires.
- `DischargePrescriptionRequest` : `prescriptionRequired` et `medications` sont facultatifs pendant la préparation ; chaque médicament fourni est validé, les éléments nuls sont interdits. La cohérence entre le booléen et la liste relève de la future validation métier. L'absence de prescription sera reflétée par l'étape `PRESCRIPTION` à `NOT_APPLICABLE`.
- `DischargeInstructionsRequest` : `generalRecommendations`, `activityRecommendations`, `dietaryRecommendations`, `warningSigns`, `followUpInstructions`, `followUpDepartment` sont des textes facultatifs ; `followUpDate` est une date ISO `YYYY-MM-DD` facultative.
- `MedicalValidationRequest` : `confirmed` est obligatoire et doit être `true`. Le médecin connecté est identifié côté serveur.

Exemples de requêtes :

```json
{"encounterId":"ENC-001"}
```

```json
{"prescriptionRequired":true,"medications":[{"medicationName":"MEDICAMENT_TEST","dosage":"DOSAGE_TEST"}]}
```

```json
{"prescriptionRequired":false,"medications":[]}
```

```json
{"confirmed":true}
```

La validation structurelle ne vérifie ni l'éligibilité du séjour, ni les permissions, ni les documents, ni la checklist. Ces contrôles seront effectués par les futurs services avant validation médicale. `MEDICAL_DECISION` pourra être complétée pendant l'action finale pour éviter une dépendance circulaire.

## Réponses

- `DischargeResponse` : `id`, `patientIns`, `encounterId`, `doctorInpe`, `hospitalId`, `status`, `medicalValidatedAt`, `createdAt`, `updatedAt`. Les champs de facturation et de départ administratif ne sont pas exposés. Les dates facultatives peuvent être nulles ; les dates automatiques peuvent aussi être nulles avant insertion et relecture.
- `DischargeStepResponse` : `id`, `stepType`, `status`, `completedAt`, `completedBy`, `updatedAt` ; aucune relation JPA n'est exposée.
- `DischargeDetailsResponse` : `workflow` et `steps` fournis par le futur service.
- `DischargeChecklistResponse` : `dischargeId`, `steps`, `completedRequiredSteps`, `totalRequiredSteps`, `canValidate`, `blockingReasons`. Aucun calcul n'est implémenté.
- `MedicalValidationResponse` : `dischargeId`, `encounterId`, `status`, `medicalValidatedAt` ; le futur résultat réussi doit avoir le statut `WAITING_DEPARTURE`.
- `DischargeEventResponse` : `id`, `eventType`, `actorId`, `details`, `createdAt`.

Les mappers convertissent les `LocalDateTime` interprétés en UTC en `Instant`, avec précision maximale de la milliseconde. Exemple de date JSON avec sérialisation ISO : `"2026-12-05T12:00:00.123Z"`.

## Erreurs HTTP

Les erreurs applicatives utilisent `ProblemDetail` avec `status`, `title`, `detail`, `code` stable et, pour la validation, `errors` contenant des couples `field` et `message`. Les messages de validation sont volontairement génériques et ne contiennent pas la valeur rejetée. Le traitement d'authentification et d'autorisation reste celui de Spring Security ; le format de ces réponses relève de sa configuration.

```json
{"status":400,"title":"Bad Request","detail":"Request validation failed.","code":"VALIDATION_ERROR","errors":[{"field":"encounterId","message":"Invalid value."}]}
```

- 404 : `DISCHARGE_NOT_FOUND`, `DISCHARGE_STEP_NOT_FOUND`.
- 409 : `DISCHARGE_ALREADY_EXISTS`, `INVALID_DISCHARGE_TRANSITION`.
- 422 : `DISCHARGE_VALIDATION_FAILED`.
- 503 : `DPI_SERVICE_UNAVAILABLE`.
- 400 : `VALIDATION_ERROR`, y compris JSON illisible.
- 500 : `INTERNAL_SERVER_ERROR` ; aucun message interne ou trace n'est exposé.

Les erreurs de sécurité ne sont pas interceptées par les exceptions métier. Les erreurs de base de données ne sont pas automatiquement assimilées à un doublon. Les règles d'accès, les codes de blocage de checklist, les profils FHIR, les limites des champs médicaux et la persistance des brouillons restent à confirmer avec P4 et G4.
