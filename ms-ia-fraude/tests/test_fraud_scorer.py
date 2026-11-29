import json
import sys
import unittest
from pathlib import Path

SERVICE_DIR = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(SERVICE_DIR))

from app.main import FraudAnalyzeRequest, analyze_fraud


class FraudScorerTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        payload_path = SERVICE_DIR.parent / "doc" / "payloads" / "g1-ms-ia-fraude.json"
        cls.contrat = json.loads(payload_path.read_text(encoding="utf-8"))

    def test_fse_nominale_recommandee_pour_liquidation_en_24h(self):
        requete = FraudAnalyzeRequest(**self.contrat["request_body"])
        reponse = analyze_fraud(requete)

        self.assertEqual(reponse["risk_level"], "LOW")
        self.assertEqual(reponse["decision_recommandee"], "LIQUIDATION_24H")
        self.assertIs(reponse["supervision_humaine_requise"], False)

    def test_risque_eleve_suspendu_pour_controle_humain(self):
        requete = FraudAnalyzeRequest(**{
            **self.contrat["request_body"],
            "fse_id": "FSE-2026-00999",
            "montant_total_facture": 950.0,
            "actes_ngap": ["CS-150", "BIO-120", "IMG-1800", "PHARM-300", "CG-100"],
            "acts_last_30d": 12,
            "doctor_daily_volume": 75,
            "provider_pair_density": 0.88,
        })
        reponse = analyze_fraud(requete)

        self.assertEqual(reponse["risk_level"], "HIGH")
        self.assertEqual(reponse["decision_recommandee"], "SUSPENSION_CONTROLE_APPROFONDI")
        self.assertIs(reponse["supervision_humaine_requise"], True)
        self.assertIn(
            "Dépassement élevé du montant facturé par rapport au Tarif National de Référence (TNR)",
            reponse["explanations"],
        )

    def test_cles_de_reponse_conformes_au_contrat(self):
        requete = FraudAnalyzeRequest(**self.contrat["request_body"])
        reponse = analyze_fraud(requete)

        self.assertEqual(reponse.keys(), self.contrat["response_200"].keys())
        self.assertEqual(reponse["fse_id"], requete.fse_id)
