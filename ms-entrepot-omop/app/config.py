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


def get_sources_stats() -> dict[str, str]:
    """Parse SOURCES_STATS (nom=URL séparés par des virgules)."""
    brut = os.environ.get("SOURCES_STATS", "").strip()
    if not brut:
        return {}
    sources: dict[str, str] = {}
    for item in brut.split(","):
        item = item.strip()
        if not item:
            continue
        if "=" not in item:
            raise ValueError(f"Entrée SOURCES_STATS invalide (attendu nom=URL) : {item}")
        nom, url = item.split("=", 1)
        nom, url = nom.strip(), url.strip()
        if not nom or not url:
            raise ValueError(f"Entrée SOURCES_STATS invalide (nom ou URL vide) : {item}")
        sources[nom] = url
    return sources


def get_collecte_database_url() -> str:
    """URL PostgreSQL pour le rôle collecte_hdh."""
    url = os.environ.get("COLLECTE_DATABASE_URL")
    if not url:
        raise RuntimeError("La variable d'environnement COLLECTE_DATABASE_URL est absente ou vide.")
    return url


def get_hub_token_url() -> str:
    url = os.environ.get("HUB_TOKEN_URL")
    if not url:
        raise RuntimeError("La variable d'environnement HUB_TOKEN_URL est absente ou vide.")
    return url


def get_hub_client_id() -> str:
    cid = os.environ.get("HUB_CLIENT_ID")
    if not cid:
        raise RuntimeError("La variable d'environnement HUB_CLIENT_ID est absente ou vide.")
    return cid


def get_hub_client_secret() -> str:
    secret = os.environ.get("HUB_CLIENT_SECRET")
    if not secret:
        raise RuntimeError("La variable d'environnement HUB_CLIENT_SECRET est absente ou vide.")
    return secret


def get_stats_scope() -> str:
    return os.environ.get("STATS_SCOPE") or "stats.read"


def get_collecte_timeout_connexion_s() -> float:
    return float(os.environ.get("COLLECTE_TIMEOUT_CONNEXION_S") or 5)


def get_collecte_timeout_lecture_s() -> float:
    return float(os.environ.get("COLLECTE_TIMEOUT_LECTURE_S") or 10)


def get_collecte_taille_max_octets() -> int:
    return int(os.environ.get("COLLECTE_TAILLE_MAX_OCTETS") or 1048576)


def get_collecte_intervalle_min() -> int:
    return int(os.environ.get("COLLECTE_INTERVALLE_MIN") or 60)
