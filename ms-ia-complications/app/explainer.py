"""Interface d'explicabilité des prédictions (point de branchement du module M4)."""

from __future__ import annotations

import importlib
from typing import Any

import numpy as np
import pandas as pd

from app.schemas import FacteurExplicatif


def _charger_module_m4() -> Any | None:
    """Tente de charger le module d'explicabilité de M4 s'il est présent."""
    for nom_module in ("app.explicabilite", "app.explainability"):
        try:
            return importlib.import_module(nom_module)
        except ModuleNotFoundError:
            continue
    return None


def _extraire_importances(model: Any) -> np.ndarray | None:
    if hasattr(model, "feature_importances_"):
        return np.asarray(model.feature_importances_, dtype=float)
    if hasattr(model, "coef_"):
        return np.asarray(model.coef_[0], dtype=float)
    if hasattr(model, "named_steps") and "clf" in model.named_steps:
        return _extraire_importances(model.named_steps["clf"])
    return None


def expliquer_prediction(
    model: Any,
    X_pret: pd.DataFrame,
    features_brutes: dict[str, float | None],
    top_k: int = 5,
) -> list[FacteurExplicatif]:
    """
    Retourne les principaux facteurs expliquant la prédiction.

    Si le module M4 (``app.explicabilite`` ou ``app.explainability``) expose
    ``expliquer_prediction``, il est utilisé en priorité. Sinon, repli propre sur
    les importances du modèle afin que ``POST /predict`` reste opérationnel.
    """
    module_m4 = _charger_module_m4()
    if module_m4 is not None and hasattr(module_m4, "expliquer_prediction"):
        brut = module_m4.expliquer_prediction(model, X_pret, features_brutes, top_k=top_k)
        return [
            item if isinstance(item, FacteurExplicatif) else FacteurExplicatif(**item)
            for item in brut
        ]

    importances = _extraire_importances(model)
    if importances is None:
        return []

    colonnes = list(X_pret.columns)
    fournies = set(features_brutes.keys())
    paires = [
        (col, float(imp))
        for col, imp in zip(colonnes, importances)
        if not col.startswith("manquant_") and col in fournies
    ]
    if not paires:
        paires = [
            (col, float(imp))
            for col, imp in zip(colonnes, importances)
            if not col.startswith("manquant_")
        ]

    paires.sort(key=lambda item: abs(item[1]), reverse=True)
    resultats: list[FacteurExplicatif] = []
    for col, imp in paires[:top_k]:
        impact = "augmente_risque" if imp > 0 else ("diminue_risque" if imp < 0 else "neutre")
        resultats.append(
            FacteurExplicatif(
                variable=col,
                valeur=features_brutes.get(col),
                contribution=round(imp, 6),
                impact=impact,
                description="Importance globale du modèle (repli en attente du module M4)",
            )
        )
    return resultats
