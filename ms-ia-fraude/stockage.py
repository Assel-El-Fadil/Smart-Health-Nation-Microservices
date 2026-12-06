"""Connexion transactionnelle à l’historique PostgreSQL ou SQLite."""

import os
import sqlite3
from contextlib import closing, contextmanager
from pathlib import Path


DestinationHistorique = Path | str
SCHEMA_HISTORIQUE = Path(__file__).with_name("schema_historique.sql")


def historique_configure(sqlite_local: Path) -> DestinationHistorique:
    return os.getenv("FRAUDE_DATABASE_URL") or sqlite_local


class RequetesHistorique:
    """Conserve un seul jeu de requêtes SQL paramétrées pour les deux moteurs."""

    def __init__(self, curseur, marqueur: str):
        self.curseur = curseur
        self.marqueur = marqueur

    def execute(self, sql: str, parametres: tuple):
        return self.curseur.execute(sql.replace("?", self.marqueur), parametres)

    def executemany(self, sql: str, lignes):
        self.curseur.executemany(sql.replace("?", self.marqueur), lignes)


@contextmanager
def transaction_historique(destination: DestinationHistorique, session: str):
    if isinstance(destination, Path):
        with closing(sqlite3.connect(destination)) as base:
            base.executescript(SCHEMA_HISTORIQUE.read_text(encoding="utf-8"))
            with base, closing(base.cursor()) as curseur:
                curseur.execute("BEGIN IMMEDIATE")
                yield RequetesHistorique(curseur, "?")
        return

    import psycopg

    with psycopg.connect(destination) as base, base.cursor() as curseur:
        # Les écritures de la même session se suivent, même avec plusieurs workers.
        curseur.execute(
            "SELECT pg_advisory_xact_lock(hashtextextended(%s, 0))",
            (f"ms-ia-fraude:{session}",),
        )
        yield RequetesHistorique(curseur, "%s")
