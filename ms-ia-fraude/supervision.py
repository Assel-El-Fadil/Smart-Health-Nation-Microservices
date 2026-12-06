"""Agrégats de supervision des soumissions Kafka réelles."""

import os
import sqlite3
from collections import Counter
from contextlib import closing
from datetime import datetime, timezone
from functools import lru_cache
from pathlib import Path
from typing import Annotated

import jwt
from fastapi import APIRouter, Depends, HTTPException
from fastapi.security import HTTPAuthorizationCredentials, HTTPBearer

from stockage import DestinationHistorique, historique_configure

router = APIRouter()
bearer = HTTPBearer(auto_error=False)
SESSIONS = ("kafka.fse.validee.reel", "kafka.fse.validee.pharmacie.reel")
STATUTS = ("OK", "ALERTE", "CONTROLE_NON_EFFECTUE")
NIVEAUX = ("LOW", "MEDIUM", "HIGH")
SCOPES = {"stats.read", "SCOPE_stats.read"}
ROLES = {"SUPER_ADMIN", "ROLE_SUPER_ADMIN", "SUPERVISION", "ROLE_SUPERVISION"}
HISTORIQUE_KAFKA = Path(__file__).with_name(".kafka-fraude.sqlite3")


@lru_cache(maxsize=4)
def client_jwks(uri: str) -> jwt.PyJWKClient:
    return jwt.PyJWKClient(uri, timeout=3)


def contient(claim: object, valeurs: set[str], *, scope: bool = False) -> bool:
    if scope and isinstance(claim, str):
        claim = claim.split()
    return isinstance(claim, list) and any(isinstance(v, str) and v in valeurs for v in claim)


def verifier_jeton(credentials: HTTPAuthorizationCredentials | None) -> dict:
    unauthorized = HTTPException(401, "Jeton Bearer valide requis.", headers={"WWW-Authenticate": "Bearer"})
    if credentials is None:
        raise unauthorized
    try:
        client = client_jwks(os.getenv("IDENTITY_JWK_SET_URI", "http://localhost:8001/oauth2/jwks"))
        key = client.get_signing_key_from_jwt(credentials.credentials)
        claims = jwt.decode(
            credentials.credentials,
            key.key,
            algorithms=["RS256"],
            issuer=os.getenv("IDENTITY_ISSUER", "http://localhost:8001"),
            audience=os.getenv("JWT_AUDIENCE", "platform-api"),
        )
    except jwt.PyJWKClientConnectionError as error:
        raise HTTPException(503, "Clés de validation indisponibles.") from error
    except (jwt.PyJWTError, ValueError, TypeError) as error:
        raise unauthorized from error
    return claims


def autoriser_supervision(
    credentials: Annotated[HTTPAuthorizationCredentials | None, Depends(bearer)],
) -> None:
    claims = verifier_jeton(credentials)
    if not (
        contient(claims.get("scope"), SCOPES, scope=True)
        or contient(claims.get("scp"), SCOPES, scope=True)
        or contient(claims.get("roles"), ROLES)
    ):
        raise HTTPException(403, "Accès aux statistiques refusé.")


def lire_agregats(destination: DestinationHistorique) -> list[tuple]:
    if isinstance(destination, Path):
        if not destination.is_file():
            return []
        requete = """
            SELECT json_extract(resultat, '$.statut') AS statut,
                   json_extract(resultat, '$.scoring.risk_level') AS risque, COUNT(*)
            FROM soumission WHERE session IN (?, ?) GROUP BY statut, risque
        """
        with closing(sqlite3.connect(f"{destination.resolve().as_uri()}?mode=ro", uri=True)) as base:
            return base.execute(requete, SESSIONS).fetchall()

    import psycopg

    requete = """
        SELECT resultat::jsonb ->> 'statut' AS statut,
               resultat::jsonb #>> '{scoring,risk_level}' AS risque, COUNT(*)
        FROM soumission WHERE session IN (%s, %s) GROUP BY statut, risque
    """
    with psycopg.connect(destination) as base:
        return base.execute(requete, SESSIONS).fetchall()


@router.get("/api/v1/fraude/stats", dependencies=[Depends(autoriser_supervision)])
def stats() -> dict:
    maintenant = datetime.now(timezone.utc).isoformat().replace("+00:00", "Z")
    sqlite_local = Path(os.getenv("FRAUDE_KAFKA_DB", str(HISTORIQUE_KAFKA)))
    lignes = lire_agregats(historique_configure(sqlite_local))
    statuts, risques = Counter(), Counter()
    total = 0
    for statut, risque, nombre in lignes:
        total += nombre
        statuts[statut] += nombre
        risques[risque] += nombre

    return {
        "source": "fraude",
        "genere_le": maintenant,
        "elements": [
            {
                "code": "soumissions_kafka_enregistrees",
                "libelle": "Soumissions Kafka enregistrées",
                "affichage": "kpi",
                "donnees": {"valeur": total, "unite": "soumissions"},
            },
            {
                "code": "soumissions_par_statut_controle",
                "libelle": "Soumissions par statut de contrôle",
                "affichage": "barres",
                "donnees": {"categories": [{"categorie": s, "valeur": statuts[s]} for s in STATUTS]},
            },
            {
                "code": "soumissions_par_niveau_risque",
                "libelle": "Soumissions scorées par niveau de risque",
                "affichage": "barres",
                "donnees": {
                    "effectif": sum(risques[niveau] for niveau in NIVEAUX),
                    "categories": [{"categorie": niveau, "valeur": risques[niveau]} for niveau in NIVEAUX],
                },
            },
        ],
    }
