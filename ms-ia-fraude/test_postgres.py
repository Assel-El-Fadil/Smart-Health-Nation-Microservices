import os
import unittest
from concurrent.futures import ThreadPoolExecutor
from datetime import datetime, timezone
from unittest.mock import patch
from uuid import uuid4

from fastapi.testclient import TestClient

from kafka_worker import EvenementFSE, traiter_evenement
from main import FSE, FSE_DEMO, app


DSN_TEST = os.getenv("FRAUDE_TEST_DATABASE_URL")


def creer_evenement(index: int) -> EvenementFSE:
    return EvenementFSE(
        event_id=uuid4(),
        event_type="fse.validee",
        schema_version=1,
        occurred_at=datetime.now(timezone.utc),
        payload=FSE.model_validate(FSE_DEMO[index]),
    )


@unittest.skipUnless(DSN_TEST, "PostgreSQL de test non configuré")
class TestHistoriquePostgres(unittest.TestCase):
    def setUp(self):
        import psycopg

        self.session = f"test-postgres-{uuid4()}"
        self.base = self.enterContext(psycopg.connect(DSN_TEST, autocommit=True))

    def compter(self):
        soumissions = self.base.execute(
            "SELECT COUNT(*) FROM soumission WHERE session=%s", (self.session,)
        ).fetchone()[0]
        evenements = self.base.execute(
            "SELECT COUNT(*) FROM evenement_fse WHERE session=%s", (self.session,)
        ).fetchone()[0]
        return soumissions, evenements

    def test_kafka_a_g_et_rejeu_restant_a_deux_analyses(self):
        a, g = creer_evenement(0), creer_evenement(6)
        with patch("kafka_worker.SESSION_KAFKA", self.session):
            resultats = [traiter_evenement(event, DSN_TEST) for event in (a, g, a)]

        self.assertEqual([r.statut for r in resultats], ["OK", "ALERTE", "OK"])
        self.assertFalse(resultats[1].controles["validite_inpe"])
        self.assertTrue(resultats[2].rejouee)
        self.assertEqual(self.compter(), (2, 2))

    def test_deux_facturations_concurrentes_du_meme_acte(self):
        a, c = creer_evenement(0), creer_evenement(2)
        with patch("kafka_worker.SESSION_KAFKA", self.session), ThreadPoolExecutor(2) as workers:
            en_attente = [workers.submit(traiter_evenement, event, DSN_TEST) for event in (a, c)]
            resultats = [operation.result(timeout=5) for operation in en_attente]

        self.assertCountEqual([r.statut for r in resultats], ["OK", "ALERTE"])
        accepte = next(r for r in resultats if r.statut == "OK")
        doublon = next(r for r in resultats if r.statut == "ALERTE")
        self.assertEqual(doublon.fse_precedentes, [accepte.fse_id])
        self.assertEqual(self.compter(), (2, 2))

    def test_api_utilise_postgres_si_url_configuree(self):
        session_api = uuid4()
        with patch.dict(os.environ, {"FRAUDE_DATABASE_URL": DSN_TEST}), TestClient(app) as client:
            reponse = client.post(
                f"/api/v1/fraude/analyze?session_demo={session_api}", json=FSE_DEMO[0]
            )
        self.assertEqual(reponse.status_code, 200)
        self.assertEqual(reponse.json()["statut"], "OK")
        resultat = self.base.execute(
            "SELECT fse_id FROM soumission WHERE session=%s", (str(session_api),)
        ).fetchone()
        self.assertEqual(resultat, (FSE_DEMO[0]["fse_id"],))
