# Contrat d'intégration G4 provisoire

**Mise à jour étape 13 :** l'adaptateur HTTP P4 existe et contient deux routes de lecture hypothétiques ; elles ne sont pas confirmées par une implémentation ou un OpenAPI G4 dans ce dépôt. Aucun nouveau contrat documentaire ou de publication n'a été implémenté. Les opérations manquantes, le comportement des placeholders et le risque de facturation de démonstration sont détaillés dans [MYSQL_G4_INTEGRATION.md](MYSQL_G4_INTEGRATION.md).

G4 est propriétaire du DPI. P3 aura besoin d'informations patient et séjour, d'un résumé clinique limité et de l'enregistrement des documents nécessaires à la sortie. Ce contrat Java permet de développer et tester localement ; il ne décrit ni des endpoints ni des profils FHIR validés. P4 conserve la responsabilité de la clôture du séjour ; aucune opération de clôture n'est présente ici.

## État du dépôt

`ms-mdp-clinique` ne contient qu'un README décrivant le DPI et la route envisagée `/fhir/v1/mdp/**` : aucun contrôleur, OpenAPI ou contrat de ressource implémenté n'a été identifié. Le portail P1 dispose de `G4DpiFhirClient`, d'un adaptateur `FhirG4DpiClient` basé sur `RestClient` et d'un mock, avec ses propres hypothèses de lecture FHIR. Ces hypothèses ne démontrent pas la disponibilité d'une API G4 réelle. Aucun appel réseau n'est effectué par ce microservice à cette étape.

## Interface interne et données

`G4DpiClient` fournit `getPatientByIns`, `getEncounterById`, `getClinicalSummary`, `getDocuments`, `getDocument`, et les trois opérations `saveDischargeReport`, `saveDischargePrescription`, `saveDischargeInstructions`. Les opérations d'écriture utilisent provisoirement les DTOs de requête G5 existants ; il faudra les adapter aux contrats G4. Il n'y a ni règle d'éligibilité ni contrôle de permission dans le client.

- `G4PatientDto` : INS, référence technique, nom, prénom, date de naissance, genre.
- `G4EncounterDto` : identifiant, INS, établissement, médecin, service, classe, statut et dates UTC. Ces champs et identifiants restent à confirmer. Le médecin référencé ne définit pas à lui seul les droits d'accès.
- `G4ClinicalSummaryDto` : motif, diagnostics, observations, examens, traitements, allergies et antécédents minimaux.
- `G4DocumentReferenceDto` : identifiant, séjour, type, statut et date UTC d'une référence interne. Le nom ne suppose pas l'usage effectif de la ressource FHIR DocumentReference.

Correspondance FHIR R4 indicative, non contractuelle :

| Besoin | Ressource possible |
|---|---|
| Patient | Patient |
| Séjour | Encounter |
| Diagnostics | Condition |
| Observations | Observation |
| Allergies | AllergyIntolerance |
| Ordonnance | MedicationRequest |
| Rapports d'examens | DiagnosticReport |
| Compte rendu et références | Composition, Bundle ou DocumentReference |
| Suivi | CarePlan, si applicable |

Les valeurs `IMP`, `AMB`, `in-progress` et `finished` des fixtures sont des exemples inspirés de FHIR ; elles ne prouvent pas le format exposé par G4. Les types `DISCHARGE_REPORT`, `DISCHARGE_PRESCRIPTION`, `DISCHARGE_INSTRUCTIONS` et le statut `RECORDED` sont propres au mock, pas des statuts FHIR.

## Simulation

Activer explicitement le profil Spring `dev` ou `test` et la propriété `g4.dpi.mode=mock`. Le bean est absent sans cette propriété, sans profil adéquat, ou si `prod` ou `production` est actif, même avec `dev`. Les noms de profil doivent être correctement configurés par le déploiement : un environnement réel ne doit jamais activer `dev` ou `test`. Aucun adaptateur réel n'est fourni ; un futur service qui exige un `G4DpiClient` échouera au démarrage si aucun bean n'est configuré.

Les fixtures sont entièrement fictives. `ENC-001` est une hospitalisation active, `ENC-002` terminée, `ENC-003` ambulatoire, `ENC-004` dans `HOSP-002` et `ENC-005` associé à `TEST-INPE-002`. Les identifiants inconnus produisent une erreur explicite. La disponibilité se contrôle par `setUnavailable`, l'échec de chaque type d'écriture par `setWriteFailure`, et `reset` efface les références et réinitialise les contrôles.

Les appels d'écriture n'examinent ni ne conservent le contenu transmis : seule une référence factice est conservée en mémoire par instance. Chaque tentative réussie crée une nouvelle référence numérotée et horodatée de manière déterministe ; une répétition crée donc un doublon simulé. Ce comportement ne constitue pas une promesse d'idempotence G4. Le mock est uniquement destiné à des données fictives ; il n'est ni un stockage de brouillons ni une persistance de production.

Les erreurs internes distinguent `G4ResourceNotFoundException` (type `PATIENT`, `ENCOUNTER` ou `DOCUMENT`), `DpiServiceUnavailableException`, `G4DocumentWriteException` et `G4InvalidResponseException` réservée à un futur adaptateur. Les messages n'incluent pas les identifiants ou données cliniques. Les futurs services devront définir le mapping HTTP de ces nouvelles erreurs ; une autorisation G4 refusée ne doit pas être assimilée à une indisponibilité.

## À confirmer avec G4 et G1

- Recherche patient par INS, identifiants, formats et droits d'accès.
- Récupération du séjour et des données cliniques, valeurs et profils FHIR réellement exposés.
- Création, récupération, modification et publication des brouillons et documents validés ; références retournées.
- Stratégie de répétition, idempotence, traitement des doublons et synchronisation.
- Authentification et autorisation interservices, URL ou découverte du service, timeouts et traitement des refus, erreurs et réponses invalides. Aucune URL, aucun délai ni secret réel n'est fixé ici.

Tests unitaires isolés depuis ce dossier :

```powershell
mvn '-Dtest=MockG4DpiClientTest,MockG4ConfigurationTest' test
```
