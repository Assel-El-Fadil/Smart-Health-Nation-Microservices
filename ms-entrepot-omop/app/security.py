"""
Dépendances de sécurité pour les routes de supervision.
"""

from __future__ import annotations

import os

from fastapi import HTTPException


def exiger_supervision() -> str:
    """Retourne l'identifiant client autorisé ou 503 si la vérification JWT n'est pas configurée."""
    # TODO: remplacer par la vraie vérification JWT (RS256, JWKS, rôle ROLE_SUPERVISION)
    # quand elle sera disponible.
    mode = os.environ.get("SUPERVISION_AUTH_MODE") or "dev"
    if mode == "dev":
        return "dev-local"
    raise HTTPException(status_code=503, detail="Vérification JWT non configurée")
