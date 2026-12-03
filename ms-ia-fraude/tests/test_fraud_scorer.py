import json
import sys
import unittest
from pathlib import Path
from types import SimpleNamespace

import numpy as np

SERVICE_DIR = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(SERVICE_DIR))

from app.main import FraudAnalyzeRequest, analyze_fraud
from app.ml.fraud_scorer import EXPLANATIONS_FR, FraudScoringEngine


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

        self.assertEqual(reponse.keys(), self.contrat["response_200"].keys() | {
            "requires_human_review", "top_reasons",
        })
        self.assertEqual(reponse["fse_id"], requete.fse_id)


def test_img_1800_surfacture_exige_une_revue_humaine():
    requete = FraudAnalyzeRequest(
        fse_id="FSE-IMG-1800", ins="INS-MA-2026-88492014", inpe_praticien="045123789",
        date_soin="2026-11-19", montant_total_facture=7500, base_tnr=1800, actes_ngap=["IMG-1800"],
    )

    reponse = analyze_fraud(requete)

    assert reponse["risk_level"] in {"MEDIUM", "HIGH"}
    assert reponse["requires_human_review"] is reponse["supervision_humaine_requise"] is True
    assert "Tarif National de Référence" in reponse["top_reasons"][0]
    assert reponse["top_reasons"][0] in reponse["explanations"]


def test_tree_explainer_classe_les_contributions_et_retombe_sur_numpy(monkeypatch):
    class Explainer:
        def __init__(self, model, *, feature_perturbation):
            assert model["trees"][0]["values"].shape[1] == 1
            assert feature_perturbation == "tree_path_dependent"

        def shap_values(self, x):
            assert x.shape == (1, 5)
            return np.array([[0.1, -0.3, 0.0, 0.4, 0.0]])

    monkeypatch.setitem(sys.modules, "shap", SimpleNamespace(TreeExplainer=Explainer))
    moteur = FraudScoringEngine()

    def analyse():
        return moteur.analyze("FSE-TEST", 250, 150, ["CS-150"])["top_reasons"]

    assert analyse() == [EXPLANATIONS_FR["doctor_daily_volume"], EXPLANATIONS_FR["amount_ratio_to_tnr"]]
    monkeypatch.setattr(moteur._tree_explainer, "shap_values", lambda x: np.array([np.nan]))
    assert EXPLANATIONS_FR["amount_ratio_to_tnr"] in analyse()
