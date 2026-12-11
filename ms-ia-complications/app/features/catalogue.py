"""
Catalogue des codes cliniques utilisés pour construire les features.

Les codes sont écrits au format des colonnes ``*_source_value`` de l'entrepôt : ``"système|code"``.
On s'appuie sur ces codes d'origine et non sur les ``*_concept_id`` OMOP, souvent à 0 (code non traduit).

Origine des codes : ceux relevés dans les données d'exemple de l'entrepôt
(``ms-entrepot-omop/data/samples``, dossiers de type Synthea) et les codes usuels du diabète de type 2.
Les listes marquées « à valider » doivent être confirmées avec M1 sur les vraies données.
"""

from __future__ import annotations

from dataclasses import dataclass

LOINC = "http://loinc.org"
SNOMED = "http://snomed.info/sct"
RXNORM = "http://www.nlm.nih.gov/research/umls/rxnorm"

# v_person.gender_concept_id
HOMME = 8507
FEMME = 8532

# v_drug.drug_type_concept_id : un médicament prescrit puis délivré donne deux lignes
PRESCRIT = 32838
DELIVRE = 32825


def code(systeme: str, valeur: str) -> str:
    """Code au format des colonnes *_source_value de l'entrepôt : ``"système|code"``."""
    return f"{systeme}|{valeur}"


def _codes(systeme: str, *valeurs: str) -> frozenset[str]:
    return frozenset(code(systeme, v) for v in valeurs)


# ---------------------------------------------------------------------------------------------------
# Analyses biologiques et constantes (mesures)
# ---------------------------------------------------------------------------------------------------

@dataclass(frozen=True)
class Analyse:
    """Une analyse suivie : ses codes LOINC, son unité attendue et ses bornes plausibles."""

    nom: str                 # préfixe des features, ex. "hba1c" -> hba1c_derniere, hba1c_moyenne…
    libelle: str             # libellé lisible pour le médecin (explicabilité, M4)
    codes: frozenset[str]
    unite: str               # unité attendue (unit_source_value)
    minimum: float           # en dehors de [minimum, maximum] : valeur aberrante, écartée
    maximum: float
    autres_unites: frozenset[str] = frozenset()  # écritures équivalentes de la même unité, acceptées

    @property
    def unites_acceptees(self) -> frozenset[str]:
        return self.autres_unites | {self.unite}


ANALYSES: tuple[Analyse, ...] = (
    # Équilibre glycémique
    Analyse("hba1c", "Hémoglobine glyquée (HbA1c)", _codes(LOINC, "4548-4"), "%", 3, 20),
    Analyse("glycemie", "Glycémie", _codes(LOINC, "2339-0", "2345-7"), "mg/dL", 20, 1000),
    # Fonction rénale (néphropathie diabétique)
    Analyse("creatinine", "Créatinine", _codes(LOINC, "38483-4", "2160-0"), "mg/dL", 0.1, 20),
    # Jeu de M1 : 476 DFG notés « mL/min » (même grandeur, unité abrégée par la source) : acceptés
    Analyse("dfg", "Débit de filtration glomérulaire (DFG)", _codes(LOINC, "33914-3"),
            "mL/min/{1.73_m2}", 1, 200, autres_unites=frozenset({"mL/min"})),
    Analyse("microalbuminurie", "Microalbuminurie / créatinine urinaire", _codes(LOINC, "14959-1"),
            "mg/g", 0, 5000),
    Analyse("uree", "Urée sanguine", _codes(LOINC, "6299-2"), "mg/dL", 1, 300),
    Analyse("potassium", "Potassium", _codes(LOINC, "6298-4"), "mmol/L", 1.5, 10),
    # Bilan lipidique (risque cardiovasculaire)
    Analyse("ldl", "Cholestérol LDL", _codes(LOINC, "18262-6"), "mg/dL", 10, 500),
    Analyse("hdl", "Cholestérol HDL", _codes(LOINC, "2085-9"), "mg/dL", 5, 200),
    Analyse("cholesterol_total", "Cholestérol total", _codes(LOINC, "2093-3"), "mg/dL", 50, 700),
    Analyse("triglycerides", "Triglycérides", _codes(LOINC, "2571-8"), "mg/dL", 10, 5000),
    # Constantes
    Analyse("pas", "Pression artérielle systolique", _codes(LOINC, "8480-6"), "mm[Hg]", 50, 300),
    Analyse("pad", "Pression artérielle diastolique", _codes(LOINC, "8462-4"), "mm[Hg]", 20, 200),
    Analyse("imc", "Indice de masse corporelle (IMC)", _codes(LOINC, "39156-5"), "kg/m2", 10, 80),
    Analyse("poids", "Poids", _codes(LOINC, "29463-7"), "kg", 2, 400),
    Analyse("frequence_cardiaque", "Fréquence cardiaque", _codes(LOINC, "8867-4"), "/min", 20, 250),
    Analyse("hemoglobine", "Hémoglobine", _codes(LOINC, "718-7"), "g/dL", 3, 25),
)

ANALYSE_PAR_CODE: dict[str, Analyse] = {c: a for a in ANALYSES for c in a.codes}


# ---------------------------------------------------------------------------------------------------
# Diagnostics : comorbidités (features) et complications (cible : jamais en feature)
# ---------------------------------------------------------------------------------------------------

COMORBIDITES: dict[str, frozenset[str]] = {
    "diabete_type2": _codes(SNOMED, "44054006"),
    "prediabete": _codes(SNOMED, "15777000"),
    "hyperglycemie": _codes(SNOMED, "80394007"),
    "hypertension": _codes(SNOMED, "59621000", "38341003"),
    "hyperlipidemie": _codes(SNOMED, "55822004"),
    "hypertriglyceridemie": _codes(SNOMED, "302870006"),
    "syndrome_metabolique": _codes(SNOMED, "237602007"),
    "obesite": _codes(SNOMED, "162864005", "408512008"),
    "anemie": _codes(SNOMED, "271737000"),
}

# Cible définie par M1 : mêmes codes que CODES_COMPLICATION de dataset/extract_dataset.py (un test vérifie
# qu'ils restent identiques). Libellés repris de M1, à vérifier avec elle : ils seront montrés au médecin (M4).
# Ces codes ne doivent JAMAIS servir de feature : ce serait donner la réponse au modèle.
COMPLICATIONS: dict[str, frozenset[str]] = {
    "nephropathie": _codes(SNOMED, "127013003"),
    "retinopathie": _codes(SNOMED, "90781000119102"),
    "neuropathie_autonome": _codes(SNOMED, "157141000119108"),
    "neuropathie": _codes(SNOMED, "1551000119108"),
    "pied_diabetique": _codes(SNOMED, "368581000119106"),
    "complication_vasculaire": _codes(SNOMED, "97331000119101"),
}

CODES_COMPLICATION: frozenset[str] = frozenset().union(*COMPLICATIONS.values())

# Atteintes trop proches de la cible pour servir de feature, même hors de la liste de M1
# (maladie rénale chronique, rétinopathie proliférante).
CODES_EXCLUS_DES_FEATURES: frozenset[str] = CODES_COMPLICATION | _codes(
    SNOMED, "431855005", "431856006", "433144002", "1501000119109")


# ---------------------------------------------------------------------------------------------------
# Médicaments : classes thérapeutiques (codes RxNorm, à valider et compléter sur les vraies données)
# ---------------------------------------------------------------------------------------------------

CLASSES_MEDICAMENTS: dict[str, frozenset[str]] = {
    # Antidiabétiques
    "metformine": _codes(RXNORM, "860975"),
    "insuline": _codes(RXNORM, "106892", "865098"),
    "agoniste_glp1": _codes(RXNORM, "897122"),
    "inhibiteur_sglt2": _codes(RXNORM, "1373463"),
    # Antihypertenseurs et hypolipémiants
    "iec": _codes(RXNORM, "314076"),
    "diuretique_thiazidique": _codes(RXNORM, "310798"),
    "inhibiteur_calcique": _codes(RXNORM, "308136"),
    "statine": _codes(RXNORM, "312961"),
}

ANTIDIABETIQUES: frozenset[str] = frozenset({"metformine", "insuline", "agoniste_glp1", "inhibiteur_sglt2"})

CLASSE_PAR_CODE: dict[str, str] = {c: classe for classe, codes in CLASSES_MEDICAMENTS.items() for c in codes}
