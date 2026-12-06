# Contrat partagé du workflow de sortie

Ce document décrit les règles prévues. La politique de transition vérifie uniquement les couples de statuts ; les permissions, conditions médicales et confirmations G4 restent à implémenter. P3 et P4 doivent valider les propositions signalées ci-dessous.

## Statuts

- `PREPARING` : préparation médicale en cours ; statut initial.
- `WAITING_MEDICAL_VALIDATION` : préparation terminée, en attente de validation médicale.
- `WAITING_DEPARTURE` : sortie médicalement validée, en attente du départ effectif.
- `WAITING_G4_SYNC` : départ confirmé, clôture du séjour chez G4 non confirmée.
- `COMPLETED` : clôture du séjour confirmée par G4 (`Encounter.status = finished`) ; terminal.
- `CANCELLED` : workflow annulé ; terminal.

## Étapes et facturation

Les quatre étapes sont `REPORT` (compte rendu validé), `PRESCRIPTION` (prescription validée si nécessaire), `MEDICAL_DECISION` (décision médicale de sortie) et `INSTRUCTIONS` (consignes expliquées ou remises). Leurs statuts sont `PENDING`, `COMPLETED` et `NOT_APPLICABLE` ; initialement `PENDING`. Seule `PRESCRIPTION` peut être déclarée `NOT_APPLICABLE` à ce stade, sur décision médicale justifiée ; voir `DISCHARGE_PRESCRIPTION.md`.

La facturation a les statuts `NOT_CREATED` (initial), `CREATED` et `FAILED`. Elle relève de P4 ; aucune logique de facturation n'est implémentée ici.

## Transitions autorisées

```mermaid
stateDiagram-v2
    [*] --> PREPARING
    PREPARING --> WAITING_MEDICAL_VALIDATION: P3
    WAITING_MEDICAL_VALIDATION --> PREPARING: P3, à confirmer
    WAITING_MEDICAL_VALIDATION --> WAITING_DEPARTURE: P3
    PREPARING --> CANCELLED: P3, à confirmer
    WAITING_MEDICAL_VALIDATION --> CANCELLED: P3, à confirmer
    WAITING_DEPARTURE --> WAITING_G4_SYNC: P4
    WAITING_DEPARTURE --> COMPLETED: P4, confirmation G4
    WAITING_G4_SYNC --> COMPLETED: P4, confirmation G4
    COMPLETED --> [*]
    CANCELLED --> [*]
```

| Statut actuel | Statuts cibles autorisés | Responsable |
|---|---|---|
| `PREPARING` | `WAITING_MEDICAL_VALIDATION`, `CANCELLED` | P3 |
| `WAITING_MEDICAL_VALIDATION` | `PREPARING`, `WAITING_DEPARTURE`, `CANCELLED` | P3 |
| `WAITING_DEPARTURE` | `WAITING_G4_SYNC`, `COMPLETED` | P4 |
| `WAITING_G4_SYNC` | `COMPLETED` | P4 |
| `COMPLETED` | Aucun | Terminal |
| `CANCELLED` | Aucun | Terminal |

Toutes les autres transitions sont interdites, y compris vers le même statut : une répétition ne constitue pas une nouvelle transition métier et est rejetée par la politique. Les valeurs nulles sont rejetées. La gestion des requêtes répétées et de leur éventuelle idempotence relève des futurs services. Les retours vers `PREPARING` et les annulations sont des propositions à confirmer avec P4. Aucun passage vers `CANCELLED` n'est autorisé après le départ effectif.

## Règles à implémenter

**Création.** Un seul workflow par `encounter_id`, conformément à l'unicité SQL ; le service initialise le workflow à `PREPARING`, les quatre étapes à `PENDING` et la facturation à `NOT_CREATED`. Le compte, l'INPE et l'établissement proviennent du JWT G1 ; l'INS et le séjour proviennent de G4. L'accès est provisoirement limité au médecin référencé pour le séjour et à son établissement. Le workflow, les étapes et l'événement `WORKFLOW_CREATED` sont enregistrés dans une transaction d'écriture ; la validation réelle du rollback sur MySQL reste à effectuer.

**Préparation médicale — P3.** Le médecin prépare et vérifie les documents nécessaires, dont les versions officielles sont gérées par G4. Une prescription peut être non nécessaire. La préparation peut être corrigée avant validation.

**Validation médicale — P3.** Un médecin autorisé doit vérifier que le séjour reste hospitalier et actif, que le compte rendu est validé, que la prescription est validée ou non applicable et que les consignes nécessaires sont expliquées ou remises. Il confirme explicitement la décision médicale ; cette étape peut être marquée `COMPLETED` lors de la validation finale afin d'éviter une dépendance circulaire dans la checklist. Les documents nécessaires doivent être enregistrés auprès de G4 selon le contrat à définir. Lors de la validation effective, renseigner `medical_validated_at` et passer à `WAITING_DEPARTURE`.

**Départ et clôture — P4.** P4 confirme le départ effectif. La facturation ne bloque pas automatiquement la sortie médicale ni le départ. `WAITING_G4_SYNC` concerne uniquement la clôture du séjour après le départ, et non une erreur de publication des documents médicaux. `COMPLETED` exige la confirmation par G4 que `Encounter.status = finished`, y compris lors du passage direct depuis `WAITING_DEPARTURE`.

## Décisions à confirmer

- Avec P4 : conditions, autorisations et traçabilité du retour en préparation et de l'annulation ; règles administratives et traitement des répétitions ; modalités du passage direct à `COMPLETED`.
- Avec G4 : critères de séjour hospitalier actif, contrats et profils FHIR, enregistrement des documents et confirmation de clôture, gestion des erreurs et réessais. Clarifier le stockage des brouillons médicaux.
- Avec G1 et P4 : rôles et permissions, contexte établissement et contrat de facturation.
