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
_IDENTITY_ISSUER_DEFAUT = "http://localhost:8001"
_JWK_SET_URI_DEFAUT = "http://localhost:8001/oauth2/jwks"
_JWT_AUDIENCE_DEFAUT = "platform-api"
_ROLES_CLAIM_DEFAUT = "roles"
_INGEST_SCOPE_DEFAUT = "entrepot.ingest"
_OPPOSITION_SCOPE_DEFAUT = "entrepot.opposition"
_ROLE_SUPERVISION_DEFAUT = "SUPER_ADMIN"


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


def get_identity_issuer() -> str:
    """Émetteur (iss) attendu dans les jetons JWT (ms-identite-ins)."""
    return os.environ.get("IDENTITY_ISSUER") or _IDENTITY_ISSUER_DEFAUT


def get_jwk_set_uri() -> str:
    """URL du JWKS de ms-identite-ins pour vérifier la signature RS256."""
    return os.environ.get("IDENTITY_JWK_SET_URI") or _JWK_SET_URI_DEFAUT


def get_jwt_audience() -> str:
    """Audience (aud) attendue dans les jetons JWT."""
    return os.environ.get("JWT_AUDIENCE") or _JWT_AUDIENCE_DEFAUT


def get_roles_claim() -> str:
    """Nom du claim portant la liste des rôles dans les jetons utilisateurs."""
    return os.environ.get("ROLES_CLAIM") or _ROLES_CLAIM_DEFAUT


def get_ingest_scope() -> str:
    """Scope requis pour appeler POST /ingest/fhir (client_credentials)."""
    return os.environ.get("INGEST_SCOPE") or _INGEST_SCOPE_DEFAUT


def get_opposition_scope() -> str:
    """Scope requis pour les opérations d'opposition."""
    return os.environ.get("OPPOSITION_SCOPE") or _OPPOSITION_SCOPE_DEFAUT


def get_role_supervision() -> str:
    """Rôle requis pour les routes de supervision (/quality/reports, /stats)."""
    return os.environ.get("ROLE_SUPERVISION") or _ROLE_SUPERVISION_DEFAUT
