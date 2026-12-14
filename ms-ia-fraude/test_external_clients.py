import json
import unittest
from io import BytesIO
from pathlib import Path
from tempfile import TemporaryDirectory
from unittest.mock import patch
from urllib.parse import parse_qs, urlsplit
from uuid import uuid4

from fastapi.testclient import TestClient

from external_clients import PAYLOADS
from main import EXEMPLE_FSE, app
from pharmacie import EvenementFacturation, traiter_facturation


class TestAdaptateursDistants(unittest.TestCase):
    def setUp(self):
        self.enterContext(patch.dict("os.environ", {
            "USE_MOCK_EXTERNAL": "false",
            "FRAUDE_G4_BASE_URL": "https://g4.test",
            "FRAUDE_G5_BASE_URL": "https://g5.test",
            "FRAUDE_G4_TOKEN": "jeton-fictif-g4",
            "FRAUDE_G5_TOKEN": "jeton-fictif-g5",
        }))
        self.ouvrir = self.enterContext(patch("external_clients.build_opener")).return_value.open
        self.client = self.enterContext(TestClient(app))

    def analyser(self, *reponses):
        self.ouvrir.side_effect = [
            reponse if isinstance(reponse, Exception) else BytesIO(json.dumps(reponse).encode())
            for reponse in reponses
        ]
        http = self.client.post("/api/v1/fraude/analyze", json=EXEMPLE_FSE)
        self.assertEqual(http.status_code, 200)
        return http.json()

    def test_accord_audit_puis_recherche_encounter(self):
        contrat = json.loads((PAYLOADS / "EXPECTED-services-transversaux.json").read_text())
        dossier = contrat["verification_rencontre_clinique"]["proposed_response_200"]
        resultat = self.analyser({"fraudAuditAllowed": True}, dossier)

        consentement, dpi = [appel.args[0] for appel in self.ouvrir.call_args_list]
        self.assertEqual(urlsplit(consentement.full_url).path, f"/fhir/v1/exchange/consent/{EXEMPLE_FSE['ins']}")
        self.assertEqual(consentement.get_header("Authorization"), "Bearer jeton-fictif-g5")
        adresse_dpi = urlsplit(dpi.full_url)
        self.assertEqual(adresse_dpi.path, "/fhir/Encounter")
        self.assertEqual(parse_qs(adresse_dpi.query), {"patient": [EXEMPLE_FSE["ins"]]})
        self.assertEqual(dpi.get_header("Authorization"), "Bearer jeton-fictif-g4")
        self.assertIsNone(resultat["controles"]["actes"])
        self.assertIsNone(resultat["controles"]["validite_inpe"])
        self.assertIsNone(resultat["controles"]["montant"])
        self.assertEqual(resultat["statut"], "CONTROLE_NON_EFFECTUE")
        self.assertNotIn("consultations_dpi", resultat)

    def test_consultation_v2_relier_l_ins_a_la_reference_patient_fhir(self):
        resultat = self.analyser(
            {"fraudAuditAllowed": True},
            {"resourceType": "Bundle", "type": "searchset", "total": 1, "entry": [
                {"resource": {"resourceType": "Encounter", "id": "cons-042", "status": "finished",
                              "subject": {"reference": "Patient/pat-001"},
                              "period": {"start": EXEMPLE_FSE["date_soin"] + "T09:00:00+01:00"}}}
            ]},
            {"resourceType": "Patient", "id": "pat-001",
             "identifier": [{"value": EXEMPLE_FSE["ins"]}]},
        )
        self.assertTrue(resultat["controles"]["patient"])
        self.assertTrue(resultat["controles"]["date"])
        self.assertIsNone(resultat["controles"]["actes"])
        self.assertEqual(resultat["statut"], "CONTROLE_NON_EFFECTUE")

    def test_refus_ou_incident_du_consentement_ne_declenche_pas_de_recherche_dpi(self):
        for consentement, attendu in (
            ({"fraudAuditAllowed": False}, False),
            ({"aiTrainingAllowed": True}, None),
            ({"fraudAuditAllowed": "true"}, None),
            (TimeoutError(), None),
        ):
            with self.subTest(consentement=consentement):
                self.ouvrir.reset_mock()
                resultat = self.analyser(consentement)
                self.assertEqual(resultat["controles"]["consentement_dpi"], attendu)
                self.assertEqual(resultat["statut"], "CONTROLE_NON_EFFECTUE")
                self.assertEqual(self.ouvrir.call_count, 1)

    def test_distingue_recherche_vide_et_dossier_indisponible(self):
        bundle = {"resourceType": "Bundle", "type": "searchset"}
        for dpi, statut in (
            ({**bundle, "total": 0}, "ALERTE"),
            ({**bundle, "total": 2}, "CONTROLE_NON_EFFECTUE"),
            ({"erreur": "format inattendu"}, "CONTROLE_NON_EFFECTUE"),
            (TimeoutError(), "CONTROLE_NON_EFFECTUE"),
        ):
            with self.subTest(dpi=dpi):
                resultat = self.analyser({"fraudAuditAllowed": True}, dpi)
                self.assertEqual(resultat["statut"], statut)

    def test_les_options_de_demo_sont_desactivees_en_mode_distant(self):
        self.assertEqual(self.client.get("/demo").status_code, 404)
        response = self.client.post("/api/v1/fraude/analyze?inclure_trace=true", json=EXEMPLE_FSE)
        self.assertEqual(response.status_code, 422)
        self.ouvrir.assert_not_called()

    def test_pharmacie_v2_respecte_le_consentement_et_recherche_le_dossier_du_patient(self):
        dossier = json.loads((PAYLOADS / "g1-dpi-v2-pharmacie-demo.json").read_text())
        self.enterContext(patch.dict("os.environ", {"FRAUDE_G4_FHIR_PATH": "/fhir/v1/mdp"}))
        for entree in dossier["entry"]:
            if entree["resource"]["resourceType"] == "MedicationDispense":
                entree["resource"]["identifier"] = [{"value": entree["resource"]["id"]}]
                entree["resource"]["id"] = "ressource-dpi-" + entree["resource"]["id"]

        repertoire = self.enterContext(TemporaryDirectory())
        historique = Path(repertoire) / "test.sqlite3"
        for accord in (False, True):
            self.ouvrir.reset_mock()
            reponses = [{"fraudAuditAllowed": accord}]
            if accord:
                reponses.append(dossier)
            self.ouvrir.side_effect = [BytesIO(json.dumps(objet).encode()) for objet in reponses]
            evenement = EvenementFacturation.model_validate({
                "event_id": uuid4(), "type": "fse.validee", "version": 1,
                "occurred_at": "2026-11-29T19:00:00Z", "fse_id": f"PH-{accord}",
                "type_fse": "PHARMACY", "ins": "INS-0000000001",
                "dispensation_id": "disp-pres108-01", "date_soins": "2026-11-21",
            })

            resultat = traiter_facturation(evenement, historique)

            self.assertEqual(resultat.controles["consentement_dpi"], accord)
            self.assertEqual(resultat.controles["dispensation_effective"], True if accord else None)
            self.assertEqual(self.ouvrir.call_count, 2 if accord else 1)
            if accord:
                dpi = self.ouvrir.call_args.args[0]
                self.assertEqual(dpi.full_url, "https://g4.test/fhir/v1/mdp/Patient/INS-0000000001/$everything")
