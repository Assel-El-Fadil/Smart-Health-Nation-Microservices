import json
import os
import unittest
from concurrent.futures import ThreadPoolExecutor
from datetime import datetime, timedelta, timezone
from decimal import Decimal
from pathlib import Path
from tempfile import TemporaryDirectory
from types import SimpleNamespace
from unittest.mock import Mock, patch

import jwt
from cryptography.hazmat.primitives.asymmetric import rsa
from fastapi.testclient import TestClient

from decisions import SESSION_DECISIONS, orienter_fse, publier_evenement_suivant
from main import app
from stockage import transaction_historique


class TestRoutageEtDecision(unittest.TestCase):
    def setUp(self):
        dossier = self.enterContext(TemporaryDirectory())
        self.base = Path(dossier) / "decisions.sqlite"
        self.enterContext(patch.dict(os.environ, {"FRAUDE_DATABASE_URL": "", "FRAUDE_KAFKA_DB": str(self.base)}))
        self.cle = rsa.generate_private_key(public_exponent=65537, key_size=2048)
        jwks = self.enterContext(patch("supervision.client_jwks"))
        jwks.return_value.get_signing_key_from_jwt.return_value = SimpleNamespace(key=self.cle.public_key())
        self.client = self.enterContext(TestClient(app))

    def jeton(self, role="AGENT_AMO", uid="42"):
        maintenant = datetime.now(timezone.utc)
        return {"Authorization": "Bearer " + jwt.encode({
            "sub": "test", "uid": uid, "roles": [role],
            "iss": os.getenv("IDENTITY_ISSUER", "http://localhost:8001"),
            "aud": os.getenv("JWT_AUDIENCE", "platform-api"),
            "exp": maintenant + timedelta(minutes=5),
        }, self.cle, algorithm="RS256")}

    def orienter(self, fse_id, score, montant=Decimal("105.00")):
        orienter_fse(self.base, fse_id, {
            "statut": "OK", "motif": "Contrôle de test", "scoring": {"fraud_score": score},
        }, montant)

    def messages(self):
        with transaction_historique(self.base, SESSION_DECISIONS) as base:
            return [json.loads(row[0]) for row in base.execute(
                "SELECT evenement FROM fraude_outbox ORDER BY cree_le, id", (),
            ).fetchall()]

    def test_seuil_et_rejeu(self):
        self.orienter("LOW", 0.39)
        self.orienter("LOW", 0.39)
        self.orienter("REVIEW", 0.4)
        paiement, alerte = self.messages()
        self.assertEqual((paiement["type"], paiement["status"], paiement["montant"]), ("paiement.ordonne", "PAID", 105))
        self.assertEqual((alerte["type"], alerte["status"]), ("fraude.alerte", "PENDING_REVIEW"))

    def test_autorisations_justification_et_rejeu_decision(self):
        self.orienter("HIGH", 0.81)
        route = "/api/v1/fraud/cases"
        self.assertEqual(self.client.get(route).status_code, 401)
        self.assertEqual(self.client.get(route, headers=self.jeton("PATIENT")).status_code, 403)
        headers = self.jeton()
        dossier, = self.client.get(route, headers=headers).json()
        decision_url = f"{route}/{dossier['id']}/decision"
        payload = {"decision": "REJECTED", "justification": "  "}
        self.assertEqual(self.client.post(decision_url, headers=headers, json=payload).status_code, 422)
        payload["justification"] = "Double facturation confirmée après revue."
        with ThreadPoolExecutor(2) as pool:
            reponses = list(pool.map(lambda _: self.client.post(decision_url, headers=headers, json=payload), range(2)))
        self.assertEqual([r.status_code for r in reponses], [200, 200])
        self.assertEqual(reponses[0].json()["decide_par"], "42")
        self.assertEqual(self.client.post(decision_url, headers=self.jeton(uid="43"), json=payload).status_code, 409)
        self.assertEqual([m["type"] for m in self.messages()], ["fraude.alerte", "paiement.ordonne"])
        self.assertEqual(self.messages()[-1]["status"], "REJECTED")

    def test_montant_manquant_met_en_revue_et_interdit_approbation(self):
        self.orienter("LEGACY", 0.2, None)
        headers = self.jeton()
        dossier, = self.client.get("/api/v1/fraud/cases", headers=headers).json()
        route = f"/api/v1/fraud/cases/{dossier['id']}/decision"
        self.assertEqual(self.client.post(route, headers=headers, json={
            "decision": "APPROVED", "justification": "Justification de test",
        }).status_code, 409)
        self.assertEqual(len(self.messages()), 1)

    def test_relais_reessaie_le_meme_evenement_apres_echec(self):
        self.orienter("LOW", 0.39)
        producer = Mock()
        producer.flush.return_value = 1
        with self.assertRaises(RuntimeError):
            publier_evenement_suivant(self.base, producer)
        premier = producer.produce.call_args.kwargs["value"]
        producer.produce.side_effect = lambda *args, **kwargs: kwargs["on_delivery"](None, None)
        producer.flush.return_value = 0
        self.assertTrue(publier_evenement_suivant(self.base, producer))
        self.assertEqual(producer.produce.call_args.kwargs["value"], premier)
        self.assertFalse(publier_evenement_suivant(self.base, producer))
