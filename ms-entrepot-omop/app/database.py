"""
Connexion PostgreSQL via psycopg3 (psycopg).

DATABASE_URL est lue à chaque ouverture de connexion (voir app/config.py).
En tests unitaires (sans DB), cette variable peut être absente ;
les fonctions d'insertion ne seront pas appelées.
"""

from __future__ import annotations

from contextlib import contextmanager
from typing import Generator

import psycopg

from app.config import get_database_url


@contextmanager
def get_connection() -> Generator[psycopg.Connection, None, None]:
    """Connexion en écriture : les transactions sont gérées par l'appelant."""
    conn = psycopg.connect(get_database_url())
    try:
        yield conn
    finally:
        conn.close()


def get_read_connection() -> psycopg.Connection:
    """Connexion en lecture (autocommit), utilisable avec `with` (contrôle qualité)."""
    return psycopg.connect(get_database_url(), autocommit=True)
