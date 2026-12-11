"""
Construit le tableau d'entraînement de M3 à partir des CSV de M1.

    python -m app.features.construire                         # dataset/output → dataset/output/features.csv
    python -m app.features.construire --entree D --sortie F

Le fichier produit contient une ligne par patient : ``person_id``, les features BRUTES (valeurs manquantes
laissées vides) et la ``cible`` en dernière colonne.

Les valeurs manquantes ne sont pas remplacées ici, volontairement : M3 doit ajuster
``PreparateurValeursManquantes`` sur sa partie d'entraînement seulement (voir valeurs_manquantes.py).
Le fichier contient des identifiants de patients : il reste dans dataset/output (non versionné).
"""

from __future__ import annotations

import argparse
from pathlib import Path

import pandas as pd

from app.features.pipeline import construire_features
from app.features.source_m1 import CIBLE, lire_dossier

SERVICE = Path(__file__).resolve().parents[2]
ENTREE_DEFAUT = SERVICE / "dataset" / "output"


def jeu_entrainement(dossier: str | Path = ENTREE_DEFAUT) -> tuple[pd.DataFrame, pd.Series]:
    """(X, y) : features brutes indexées par person_id, et cible 0/1 dans le même ordre."""
    donnees = lire_dossier(dossier)
    X = construire_features(donnees.tables)
    return X, donnees.cible.reindex(X.index)


def main(arguments: list[str] | None = None) -> Path:
    parser = argparse.ArgumentParser(description="Construit les features d'entraînement depuis les CSV de M1.")
    parser.add_argument("--entree", type=Path, default=ENTREE_DEFAUT, help="dossier des CSV de M1")
    parser.add_argument("--sortie", type=Path, default=None, help="fichier CSV produit (défaut : <entree>/features.csv)")
    options = parser.parse_args(arguments)
    sortie = options.sortie or options.entree / "features.csv"

    X, y = jeu_entrainement(options.entree)
    X.assign(**{CIBLE: y}).to_csv(sortie, index=True)

    vides = [c for c in X.columns if X[c].isna().all()]
    print(f"{len(X)} patients, {X.shape[1]} features, {int(y.sum())} avec complication -> {sortie}")
    if vides:
        print(f"{len(vides)} features toujours vides dans ce jeu (retirées par le préparateur) : {', '.join(vides)}")
    return sortie


if __name__ == "__main__":
    main()
