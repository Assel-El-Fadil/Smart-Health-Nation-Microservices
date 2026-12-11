# Features du modèle de risque de complication (M2)

Ce document décrit comment les données préparées par M1 deviennent les variables (features) du modèle
entraîné par M3. Il évolue à chaque étape.

## 1. Place de M2 dans le service

```
M1 : données          M2 : features                      M3 : modèle      M4 : explicabilité
entrepôt OMOP   ──►   1 ligne par patient,         ──►   entraînement ──► facteurs lisibles
(tables longues)      1 colonne par feature              évaluation       pour le médecin
                      (avant la date de référence)
```

- **Entrée** : des tables « longues » (une ligne par événement : mesure, diagnostic, médicament, visite)
  et une **cohorte** (un patient + sa **date de référence**, la date à laquelle on prédit).
- **Sortie** : un tableau **une ligne par patient**, une colonne par feature, que M3 utilise tel quel
  pour l'entraînement et que M5 réutilise pour `/predict`.

## 2. Indépendance vis-à-vis du format de M1

M1 a commencé avant M2 et son format n'est pas encore connu. Pour ne pas en dépendre :

- tous les noms de tables et de colonnes sont dans **`app/features/colonnes.py`** ; les calculs
  n'écrivent jamais un nom de colonne en dur ;
- par défaut, ce sont les noms des vues `recherche_vues` de l'entrepôt (`measurement_source_value`,
  `measurement_date`, `drug_type_concept_id`…), que M1 utilise probablement puisqu'elle lit ces vues ;
- quand la sortie de M1 sera connue : soit on change les constantes, soit on ajoute un petit
  adaptateur qui renomme ses colonnes. Les calculs ne changent pas.

## 3. Catalogue des codes (`app/features/catalogue.py`)

Les codes sont au format des colonnes `*_source_value` de l'entrepôt : `"système|code"`
(ex. `http://loinc.org|4548-4`). On n'utilise pas les `*_concept_id` OMOP, souvent à 0.

| Groupe | Contenu | Usage |
|---|---|---|
| `ANALYSES` | HbA1c, glycémie, créatinine, DFG, microalbuminurie, urée, potassium, LDL, HDL, cholestérol total, triglycérides, PAS, PAD, IMC, poids, fréquence cardiaque, hémoglobine | statistiques par analyse ; unité attendue et bornes plausibles pour écarter les valeurs aberrantes |
| `COMORBIDITES` | diabète de type 2, prédiabète, hyperglycémie, hypertension, hyperlipidémie, hypertriglycéridémie, syndrome métabolique, obésité, anémie | drapeaux 0/1 |
| `COMPLICATIONS` | néphropathie, maladie rénale chronique, neuropathie, rétinopathie | **jamais en feature** : candidates à la variable cible (définie par M1) |
| `CLASSES_MEDICAMENTS` | metformine, insuline, agoniste GLP-1, inhibiteur SGLT2, IEC, diurétique thiazidique, inhibiteur calcique, statine | traitements en cours, observance |

Origine : codes relevés dans les données d'exemple de l'entrepôt (`ms-entrepot-omop/data/samples`,
dossiers de type Synthea) et codes usuels du diabète de type 2. **À valider sur les vraies données de M1**,
en particulier les codes RxNorm des médicaments et les codes des complications.

## 4. Règles qui viennent de l'entrepôt

| Règle (message de l'équipe Entrepôt OMOP) | Conséquence pour les features |
|---|---|
| `person_id` identique dans toutes les régions | les features sont calculées **par `person_id`**, toutes régions confondues ; les lignes recopiées d'une région à l'autre sont dédoublonnées |
| Médicament prescrit (32838) puis délivré (32825) = 2 lignes | on sépare les deux types ; l'observance se mesure sur les délivrances |
| `quantity` seulement pour les délivrances ; `days_supply` et date de fin parfois NULL | valeurs manquantes gérées explicitement |
| `*_concept_id` = 0 si code non traduit | on travaille sur les `*_source_value` |
| Pas d'heure exacte (risque de ré-identification) | seulement les colonnes `*_date` |
| Patients consentants uniquement | les performances du modèle ne valent que pour cette population (à écrire dans le rapport de M3) |

## 5. Règle anti-fuite

Une feature n'utilise **que des événements strictement antérieurs à la date de référence** du patient.
Un résultat d'analyse postérieur, ou un diagnostic de complication, donnerait la réponse au modèle :
ses performances seraient excellentes en test et mauvaises en réalité.

La fenêtre d'observation (`app/features/fenetre.py`) applique cette règle à toutes les tables :
on garde les événements situés **de 1 à 730 jours avant** la date de référence (2 ans, réglable).
Le jour même est exclu : on ne sait pas si l'analyse du jour était disponible au moment de la prédiction.

## 6. Features calculées

### Démographie (`demographie.py`)

| Feature | Calcul |
|---|---|
| `age` | `year_of_birth` si disponible ; sinon milieu de `tranche_age` (« 60-64 » → 62, « 85+ » → 87) **recalé sur la date de référence** |
| `sexe_homme` | 1 homme (8507), 0 femme (8532), vide si inconnu |

Pourquoi recaler l'âge : l'entrepôt calcule `tranche_age` **le jour de la requête**, pas à la date de
référence. Un patient « 60-64 » en 2026 avait environ 58 ans en 2022 :
`âge ≈ milieu de tranche − (année d'extraction − année de référence)`. La date d'extraction est un
paramètre (`date_extraction`) : M1 doit la fournir.

### Analyses (`analyses.py`)

Pour chacune des 17 analyses du catalogue, 7 features (119 au total) :

| Suffixe | Sens | Exemple d'usage |
|---|---|---|
| `_derniere` | dernière valeur avant la date de référence | HbA1c actuelle |
| `_moyenne`, `_min`, `_max` | sur la fenêtre | variabilité glycémique |
| `_pente_an` | tendance (régression linéaire), en unité par an ; vide s'il n'y a qu'un jour de mesure | DFG qui baisse : atteinte rénale débutante |
| `_nb` | nombre de jours de mesure (0 si jamais mesurée) | suivi biologique |
| `_jours_depuis` | délai depuis la dernière mesure | suivi irrégulier |

Nettoyage : seules les analyses du catalogue ; valeurs non numériques écartées ; unité renseignée mais
différente de l'unité attendue écartée (pas de conversion hasardeuse) ; valeurs hors bornes plausibles
écartées ; plusieurs valeurs le même jour remplacées par leur moyenne.

Toutes les colonnes existent toujours, même pour une analyse jamais mesurée : le modèle reçoit toujours
le même tableau.

### Visites (`analyses.py`)

| Feature | Calcul |
|---|---|
| `visites_nb` | nombre de jours de consultation dans la fenêtre |
| `visites_jours_depuis` | délai depuis la dernière consultation |

## 7. Étapes

| Étape | Contenu | État |
|---|---|---|
| 1 | Squelette, `colonnes.py`, catalogue des codes, données synthétiques de test | fait |
| 2 | Fenêtre d'observation, démographie, statistiques des analyses, visites | fait |
| 3 | Médicaments (classes, observance PDC), comorbidités | à faire |
| 4 | Valeurs manquantes (`fit` / `transform`), pipeline complet, sauvegarde | à faire |
| — | Adaptateur FHIR → tables pour `/predict` | après accord avec M5 |

## 8. Questions ouvertes pour M1

1. Format de sortie : fichier (CSV, Parquet) ou DataFrame ? Noms des colonnes ?
2. Variable cible : quelle complication, sur quelle fenêtre de temps après la date de référence ?
3. Date de référence de chaque patient : comment est-elle choisie ?
4. Âge : `tranche_age` seulement, ou `year_of_birth` (si l'accès IA l'expose) ?
5. Données lues : vues `recherche_vues`, schémas régionaux, ou fichiers d'exemple ?
6. Date d'extraction des données (pour recaler `tranche_age` sur la date de référence).

## 9. Lancer les tests

```powershell
cd ms-ia-complications
python -m pip install -r requirements-dev.txt
python -m pytest
```
