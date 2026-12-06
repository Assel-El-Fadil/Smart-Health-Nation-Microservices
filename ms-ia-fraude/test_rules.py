import json
import unittest
from pathlib import Path

from rules import verifier_consultation


PAYLOADS = Path(__file__).resolve().parents[1] / "doc" / "payloads"


class TestVerifierConsultation(unittest.TestCase):
    def setUp(self):
        contrat_fraude = json.loads(
            (PAYLOADS / "g1-ms-ia-fraude.json").read_text(encoding="utf-8")
        )
        contrats_transversaux = json.loads(
            (PAYLOADS / "EXPECTED-services-transversaux.json").read_text(
                encoding="utf-8"
            )
        )
        self.fse = contrat_fraude["request_body"]
        self.dpi = contrats_transversaux["verification_rencontre_clinique"][
            "proposed_response_200"
        ]

    def test_consultation_correspondante(self):
        self.assertEqual(verifier_consultation(self.fse, self.dpi)["statut"], "OK")

    def test_recherche_sans_consultation(self):
        dpi_vide = {"resourceType": "Bundle", "type": "searchset", "total": 0}
        resultat = verifier_consultation(self.fse, dpi_vide)
        self.assertEqual(resultat["statut"], "ALERTE")
        self.assertEqual(
            resultat["motif"],
            "Consultation facturée sans trace correspondante dans le DPI",
        )

    def test_dpi_inaccessible(self):
        resultat = verifier_consultation(self.fse, None)
        self.assertEqual(resultat["statut"], "CONTROLE_NON_EFFECTUE")

    def test_champs_incompatibles(self):
        for champ, valeur in (
            ("ins", "INS-DEMO-AUTRE"),
            ("inpe_praticien", "INPE-DEMO-AUTRE"),
            ("date_soin", "2026-11-20"),
            ("actes_ngap", ["CS-150", "ACTE-DEMO-SUPPLEMENTAIRE"]),
        ):
            with self.subTest(champ=champ):
                fse = {**self.fse, champ: valeur}
                self.assertEqual(verifier_consultation(fse, self.dpi)["statut"], "ALERTE")

    def test_consultation_sans_codes_ngap(self):
        del self.dpi["entry"][0]["resource"]["actes_ngap_realises"]
        resultat = verifier_consultation(self.fse, self.dpi)
        self.assertEqual(resultat["statut"], "CONTROLE_NON_EFFECTUE")

    def test_page_suivante_non_lue(self):
        dpi_partiel = {
            "resourceType": "Bundle",
            "type": "searchset",
            "link": [{"relation": "next"}],
        }
        resultat = verifier_consultation(self.fse, dpi_partiel)
        self.assertEqual(resultat["statut"], "CONTROLE_NON_EFFECTUE")
