# Contrats applicatifs provisoires

Ces DTO ne créent aucun endpoint. Les contrats médicaux ne sont pas des profils FHIR définitifs et doivent être confirmés avec G4. Aucun mécanisme de persistance des brouillons médicaux n'a été décidé. Le contenu médical officiel appartient à G4 ; `discharge_db` contient uniquement les workflows, étapes et événements prévus par le schéma. `details` ne doit contenir aucune donnée clinique, et l'accès aux événements devra être autorisé.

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
