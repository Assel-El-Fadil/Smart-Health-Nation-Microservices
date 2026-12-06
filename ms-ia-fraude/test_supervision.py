import json
import os
import sqlite3
import unittest
from contextlib import closing
from datetime import datetime, timedelta, timezone
from pathlib import Path
from tempfile import TemporaryDirectory
from unittest.mock import patch
from uuid import uuid4

import jwt
from cryptography.hazmat.primitives.asymmetric import rsa
from fastapi.testclient import TestClient

from main import app
from stockage import SCHEMA_HISTORIQUE
from supervision import SESSIONS


class TestSupervision(unittest.TestCase):
    path = "/api/v1/fraude/stats"

    @classmethod
    def setUpClass(cls):
        cls.signing_key = rsa.generate_private_key(public_exponent=65537, key_size=2048)
        key = json.loads(jwt.algorithms.RSAAlgorithm.to_jwk(cls.signing_key.public_key()))
        cls.jwks = {"keys": [{**key, "kid": "stats-test", "alg": "RS256", "use": "sig"}]}

    def setUp(self):
        directory = self.enterContext(TemporaryDirectory())
        self.history = Path(directory) / "test.sqlite3"
        self.enterContext(patch.dict(os.environ, {
            "FRAUDE_KAFKA_DB": str(self.history),
            "FRAUDE_DATABASE_URL": "",
            "IDENTITY_ISSUER": "https://identite.example",
            "IDENTITY_JWK_SET_URI": "https://identite.example/oauth2/jwks",
            "JWT_AUDIENCE": "platform-api",
        }))
        self.enterContext(patch.object(jwt.PyJWKClient, "fetch_data", return_value=self.jwks))
        self.client = self.enterContext(TestClient(app))

    def bearer(self, **claims):
        token = jwt.encode({
            "sub": "service-test",
            "iss": "https://identite.example",
            "aud": "platform-api",
            "exp": datetime.now(timezone.utc) + timedelta(minutes=2),
            **claims,
        }, self.signing_key, algorithm="RS256", headers={"kid": "stats-test"})
        return {"Authorization": f"Bearer {token}"}

    def test_authentification_et_autorisation(self):
        self.assertEqual(self.client.get(self.path).status_code, 401)
        self.assertEqual(self.client.get(self.path, headers={"Authorization": "Bearer invalide"}).status_code, 401)
        for claims in ({"aud": "autre"}, {"iss": "https://autre.example"}, {"exp": 0}):
            with self.subTest(claims=claims):
                self.assertEqual(self.client.get(self.path, headers=self.bearer(scope="stats.read", **claims)).status_code, 401)
        response = self.client.get(self.path, headers={**self.bearer(scope="stats.read.other", roles=["PATIENT"]),
                                                       "X-Actor-Role": "SUPER_ADMIN"})
        self.assertEqual(response.status_code, 403)
        self.assertFalse(self.history.exists())

    def test_cumuls_sessions_reelles_et_enveloppe_sans_identifiants(self):
        with closing(sqlite3.connect(self.history)) as base, base:
            base.executescript(SCHEMA_HISTORIQUE.read_text(encoding="utf-8"))
            base.executemany("INSERT INTO soumission VALUES (?, ?, ?, ?)", [
                (session, fse, "empreinte", json.dumps({
                    "statut": statut, "scoring": scoring, "fse_id": fse, "motif": "motif confidentiel",
                }))
                for session, fse, statut, scoring in (
                    (SESSIONS[0], "FSE-confidentielle", "ALERTE", {"risk_level": "HIGH"}),
                    (SESSIONS[1], "FSE-confidentielle", "CONTROLE_NON_EFFECTUE", {"risk_level": "LOW"}),
                    (SESSIONS[1], "FSE-sans-score", "CONTROLE_NON_EFFECTUE", None),
                    ("kafka.fse.validee", "FSE-simulation", "OK", {"risk_level": "MEDIUM"}),
                )
            ])

        for claims in ({"scope": "openid stats.read"}, {"scp": ["SCOPE_stats.read"]},
                       {"roles": ["SUPER_ADMIN"]}, {"roles": ["ROLE_SUPERVISION"]}):
            with self.subTest(claims=claims):
                response = self.client.get(self.path, headers=self.bearer(**claims))
                self.assertEqual(response.status_code, 200)
                body = response.json()
                self.assertEqual(set(body), {"source", "genere_le", "elements"})
                self.assertEqual(body["source"], "fraude")
                self.assertTrue(body["genere_le"].endswith("Z"))
                self.assertEqual(datetime.fromisoformat(body["genere_le"]).utcoffset(), timedelta(0))
                elements = body["elements"]
                self.assertEqual([el["code"] for el in elements], [
                    "soumissions_kafka_enregistrees", "soumissions_par_statut_controle",
                    "soumissions_par_niveau_risque",
                ])
                self.assertTrue(all(set(el) == {"code", "libelle", "affichage", "donnees"} for el in elements))
                self.assertEqual(elements[0]["donnees"], {"valeur": 3, "unite": "soumissions"})
                self.assertEqual(elements[1]["donnees"]["categories"], [
                    {"categorie": "OK", "valeur": 0}, {"categorie": "ALERTE", "valeur": 1},
                    {"categorie": "CONTROLE_NON_EFFECTUE", "valeur": 2},
                ])
                self.assertEqual(elements[2]["donnees"], {"effectif": 2, "categories": [
                    {"categorie": "LOW", "valeur": 1}, {"categorie": "MEDIUM", "valeur": 0},
                    {"categorie": "HIGH", "valeur": 1},
                ]})
                self.assertNotIn("confidentiel", response.text)

    def test_historique_local_absent(self):
        response = self.client.get(self.path, headers=self.bearer(scope="stats.read"))
        self.assertEqual(response.status_code, 200)
        self.assertEqual(response.json()["elements"][0]["donnees"]["valeur"], 0)
        self.assertFalse(self.history.exists())

    @unittest.skipUnless(os.getenv("FRAUDE_TEST_DATABASE_URL"), "PostgreSQL de test non configuré")
    def test_agregats_postgres(self):
        import psycopg
        from psycopg import sql
        from psycopg.conninfo import make_conninfo

        dsn = os.environ["FRAUDE_TEST_DATABASE_URL"]
        schema = f"stats_{uuid4().hex}"
        with psycopg.connect(dsn, autocommit=True) as base:
            base.execute(sql.SQL("CREATE SCHEMA {}").format(sql.Identifier(schema)))
            try:
                base.execute(sql.SQL("SET search_path TO {}").format(sql.Identifier(schema)))
                base.execute(SCHEMA_HISTORIQUE.read_text(encoding="utf-8"))
                base.execute("INSERT INTO soumission VALUES (%s, %s, %s, %s)", (
                    SESSIONS[1], "reference-interne", "empreinte",
                    json.dumps({"statut": "ALERTE", "scoring": {"risk_level": "MEDIUM"}}),
                ))
                with patch.dict(os.environ, {"FRAUDE_DATABASE_URL": make_conninfo(dsn, options=f"-c search_path={schema}")}):
                    response = self.client.get(self.path, headers=self.bearer(roles=["ROLE_SUPERVISION"]))
                self.assertEqual(response.status_code, 200)
                elements = response.json()["elements"]
                self.assertEqual(elements[0]["donnees"]["valeur"], 1)
                self.assertEqual(elements[1]["donnees"]["categories"][1], {"categorie": "ALERTE", "valeur": 1})
                self.assertEqual(elements[2]["donnees"]["effectif"], 1)
                self.assertEqual(elements[2]["donnees"]["categories"][1], {"categorie": "MEDIUM", "valeur": 1})
                self.assertNotIn("reference-interne", response.text)
            finally:
                base.execute(sql.SQL("DROP SCHEMA {} CASCADE").format(sql.Identifier(schema)))
