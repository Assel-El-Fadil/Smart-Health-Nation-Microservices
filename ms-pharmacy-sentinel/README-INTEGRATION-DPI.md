# Pharmacie Sentinel — contrats G1 et G4

## Avant la remise — REST

- **G1** — `POST {PHARMACY_IDENTITY_URL}/api/v1/ins/match` avec `{"cnie":"DEMO123"}`. La réponse fournit l’INS et l’état des droits. Cet appel ne crée pas de FSE.
- **G4** — `GET {PHARMACY_DPI_URL}/fhir/v1/mdp/fhir/MedicationRequest?patient=INS-MA-2026-77120345&status=active`. G4 retourne un Bundle FHIR. Sentinel transmet le JWT du pharmacien et son officine.

## Après la remise — Kafka

Sentinel publie un `MedicationDispense` par ligne de délivrance. Le secteur de l’officine détermine le topic et l’en-tête. La clé Kafka est `prescriptionRef` (par exemple `pres-108`).

| Secteur | Topic par défaut | En-tête `pharmacy-sector` |
|---|---|---|
| Privé | `g2.dispensation.private.completed` | `PRIVATE` |
| Public | `g4.dispensation.public.completed` | `PUBLIC` |

Le [JSON fictif complet](src/test/resources/medication-dispense-g1.json) sert aussi au test de contrat des deux secteurs. Dans cet exemple, 30 unités remises à 12,50 MAD représentent 375,00 MAD. Le code de démonstration `G1-PRD-000123` doit être remplacé par la référence convenue avec G1 pour le produit et le conditionnement concernés.

| Information | Champ à lire |
|---|---|
| Identifiant de ligne | `identifier[0].value` vaut `<dispensationId>-1` pour la remise d’une seule ligne |
| INS du bénéficiaire | `subject.identifier.value` avec `system = urn:ma:ins`, issu de l’identification G1 |
| Ordonnance | `authorizingPrescription[0].reference` au format `MedicationRequest/<prescriptionRef>` |
| Pharmacien et officine | `performer[0].actor.reference` contient `Practitioner/<INPE>` et `onBehalfOf.reference` contient `Organization/<code>` |
| Date, quantité, durée | `whenHandedOver` en UTC, `quantity.value` en unités remises, `daysSupply.value` en jours |
| Médicament | `medicationCodeableConcept.coding[0]` conserve l’ATC attendu par G4. G1 sélectionne le `coding` de système `urn:g1:produit` pour lire le code facturable. |
| Prix et montant | Dans l’extension `urn:healthnation:facturation`, les sous-extensions `unitPrice` et `totalAmount` portent chacune `valueMoney.value` et `valueMoney.currency = MAD`. |

G1 utilise directement `totalAmount` pour le montant facturé de cette ligne. Il lui reste à vérifier les droits, la correspondance du produit et la création de la FSE côté consommateur. G4 peut continuer à retrouver le patient par l’ordonnance.

Chaque groupe consomme avec son propre groupe Kafka et déduplique sur `identifier[0].value`. Plusieurs remises peuvent partager une clé d’ordonnance. Un rejeu renvoie le JSON déjà enregistré, même après changement de tarif. Les anciens messages restent au format initial.

L’INS figure désormais dans les deux topics et dans l’outbox. Réserver leur accès aux consommateurs autorisés et éviter les traces contenant le corps du message. La CIN et le jeton du pharmacien restent absents du JSON.
