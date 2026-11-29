"""
Configuration de ms-entrepot-omop (G3 — Health Data Hub).

Les valeurs viennent du .env de la racine du dépôt, injecté par le
docker-compose.yml racine (DATABASE_URL y est alimenté par DATA_HUB_DATABASE_URL).

Chaque valeur est lue au moment de l'appel, jamais à l'import :
les tests modifient l'environnement avec monkeypatch.setenv.
"""

from __future__ import annotations

import os
from pathlib import Path

# Racine du service (dossier ms-entrepot-omop/)
SERVICE_DIR = Path(__file__).resolve().parent.parent

# Schémas régionaux OMOP (liste blanche, cf. db/omop_schema.sql)
REGIONS: tuple[str, ...] = ("region_fes", "region_rabat", "region_tanger")

_INS_SYSTEM_DEFAUT = "urn:ma:ins"
_ETABLISSEMENTS_CSV_DEFAUT = SERVICE_DIR / "data" / "etablissements.csv"


def get_database_url() -> str:
    url = os.environ.get("DATABASE_URL")
    if not url:
        raise RuntimeError("La variable d'environnement DATABASE_URL est absente ou vide.")
    return url


def get_pseudonym_key() -> str:
    cle = os.environ.get("PSEUDONYM_KEY")
    if not cle:
        raise ValueError("La variable d'environnement PSEUDONYM_KEY est absente ou vide.")
    return cle


def get_ins_system() -> str:
    """System FHIR qui porte l'INS dans Patient.identifier (contrat ms-identite-ins)."""
    return os.environ.get("INS_FHIR_SYSTEM") or _INS_SYSTEM_DEFAUT


def get_etablissements_csv() -> Path:
    """Référentiel établissement → région."""
    chemin = os.environ.get("ETABLISSEMENTS_CSV")
    return Path(chemin) if chemin else _ETABLISSEMENTS_CSV_DEFAUT
