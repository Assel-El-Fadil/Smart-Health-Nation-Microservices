# Consolidation territoriale des ruptures

Cette fonctionnalité agrège à la demande les signalements actifs déjà enregistrés par Pharmacy Sentinel. Elle est prête à utiliser un référentiel de territoires simulé, derrière une interface qui pourra être raccordée au service de Membre 1 sans changer l'agrégateur.

## API

`GET /api/v1/sentinel/shortages/consolidations?level=REGION`

Le JWT doit contenir `ADMIN_PHARMACIE` dans la liste `roles`. Le niveau est obligatoire et accepte `REGION`, `PROVINCE` ou `COMMUNE`. On peut limiter le résultat à un médicament en fournissant ensemble `medicationSystem` et `medicationCode`.

Exemple :

```http
GET /api/v1/sentinel/shortages/consolidations?level=PROVINCE&medicationSystem=urn:demo:medications&medicationCode=MED-001
Authorization: Bearer <token>
```

La réponse contient l'heure de calcul, la source territoriale (`DEMO` actuellement), le nombre d'officines actives sans rattachement connu et les comptes par territoire et médicament : pharmacies avec un signalement actif, pharmacies en stock faible et pharmacies en rupture. Les identifiants parentaux permettent de distinguer les territoires ayant un même code local.

Exemple abrégé :

```json
{
  "asOf": "2026-12-05T18:30:00Z",
  "territorySource": "DEMO",
  "unmappedPharmacyCount": 0,
  "results": [{
    "level": "REGION",
    "territoryCode": "DEMO-REGION-01",
    "parentTerritoryCode": null,
    "territoryName": "Region demo 01",
    "medicationSystem": "urn:demo:medications",
    "medicationCode": "MED-001",
    "reportingPharmacyCount": 2,
    "lowStockPharmacyCount": 1,
    "outOfStockPharmacyCount": 1
  }]
}
```

## Règles actuelles

- Seuls les signalements `REPORTED` sont inclus. Un signalement résolu n'est plus compté.
- Chaque officine compte une fois par médicament, grâce à la contrainte empêchant deux signalements actifs pour la même officine et la même référence.
- Le résultat est un état courant, sans fenêtre temporelle, seuil de gravité, confirmation nationale ni publication citoyenne.
- Les officines sans territoire simulé ne disparaissent pas silencieusement : leur nombre est renvoyé dans `unmappedPharmacyCount`.
- Les codes `DEMO-*` et noms de démonstration ne sont pas des codes géographiques officiels.

## Données de démonstration

Avec le profil `dpi-demo`, `application-dpi-demo.yml` fournit trois officines de démonstration réparties sur deux régions simulées. Leurs UID sont configurables avec `PHARMACY_DEMO_PHARMACIST_UID`, `PHARMACY_DEMO_PHARMACIST_UID_2` et `PHARMACY_DEMO_PHARMACIST_UID_3`; leurs codes d'officine avec les variables `PHARMACY_DEMO_OFFICE`, `PHARMACY_DEMO_OFFICE_2` et `PHARMACY_DEMO_OFFICE_3`.

Pour produire une consolidation, il faut des comptes IAM de démonstration réels ayant le rôle `PHARMACIEN`, avec les UID configurés ci-dessus, ainsi qu'un compte `ADMIN_PHARMACIE` pour appeler l'API de consolidation. Chaque pharmacien peut déclarer le même couple système/code depuis son officine.

## Raccordement à Membre 1

L'agrégateur dépend de l'interface `TerritoryDirectory`, qui reçoit les codes d'officine à résoudre et renvoie leur hiérarchie région/province/commune. Cette résolution groupée évite un appel M1 par signalement. Le fournisseur actuel, `DemoTerritoryDirectory`, lit la configuration de démonstration.

Quand Membre 1 termine son référentiel :

1. Confirmer le code d'officine et les codes hiérarchiques officiels, y compris leur portée d'unicité.
2. Obtenir l'URL, la méthode, la réponse et le mode d'authentification de l'API M1.
3. Ajouter dans `integration` un adaptateur `TerritoryDirectory` qui appelle M1 et transforme sa réponse en `PharmacyTerritory`.
4. Sélectionner cet adaptateur par configuration et garder le fournisseur `DEMO` pour les démonstrations locales.

Le contrat interne n'impose pas la persistance locale des données du référentiel. L'adaptateur M1 devra aussi définir comment traiter les officines désactivées et les changements historiques d'affectation territoriale.

## Règles à confirmer avant usage réel

Membre 4 doit valider avec l'équipe les fenêtres d'observation, les critères d'une rupture territoriale, le traitement des signalements périmés et les éventuelles règles de validation humaine. Ces règles ne sont pas codées implicitement dans cette première consolidation.
