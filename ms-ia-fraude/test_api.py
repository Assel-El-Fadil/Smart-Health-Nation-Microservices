import unittest
from pathlib import Path
from tempfile import TemporaryDirectory
from unittest.mock import patch
from uuid import uuid4

from fastapi.testclient import TestClient

from main import EXEMPLE_FSE, FSE_DEMO, app


class TestAnalyseFSE(unittest.TestCase):
    def test_scenarios_dpi(self):
        with TestClient(app) as client:
            for scenario, statut in (
                ("consultation_trouvee", "OK"),
                ("consultation_absente", "ALERTE"),
                ("dpi_indisponible", "CONTROLE_NON_EFFECTUE"),
            ):
                with self.subTest(scenario=scenario):
                    reponse = client.post(
                        "/api/v1/fraude/analyze",
                        params={"scenario_dpi": scenario},
                        json=EXEMPLE_FSE,
                    )
                    self.assertEqual(reponse.status_code, 200)
                    self.assertEqual(reponse.json()["statut"], statut)
                    self.assertEqual(reponse.json()["fse_id"], EXEMPLE_FSE["fse_id"])
                    self.assertTrue(reponse.json()["motif"])

    def test_deux_fse_comparees_au_meme_dpi(self):
        with TestClient(app) as client:
            resultats = [
                client.post(
                    "/api/v1/fraude/analyze",
                    params={"inclure_trace": "true"},
                    json=fse,
                )
                for fse in FSE_DEMO[:2]
            ]
        self.assertEqual([r.status_code for r in resultats], [200, 200])
        fse_a, fse_b = [r.json() for r in resultats]
        self.assertEqual(fse_a["statut"], "OK")
        self.assertEqual(fse_b["statut"], "ALERTE")
        self.assertNotEqual(fse_a["fse_id"], fse_b["fse_id"])
        self.assertTrue(fse_a["consultations_dpi"])
        self.assertEqual(fse_a["consultations_dpi"], fse_b["consultations_dpi"])

    def test_montant_et_base_tnr_sont_verifies_separement(self):
        with TestClient(app) as client:
            echec_montant = client.post("/api/v1/fraude/analyze", json=FSE_DEMO[3]).json()
            echec_tnr = client.post(
                "/api/v1/fraude/analyze", json={**EXEMPLE_FSE, "base_tnr": 160}
            ).json()
        for resultat, champ in ((echec_montant, "montant"), (echec_tnr, "base_tnr")):
            self.assertEqual(resultat["statut"], "ALERTE")
            self.assertFalse(resultat["controles"][champ])
            self.assertTrue(resultat["controles"]["date"])

    def test_double_facturation_et_rejeu(self):
        with TemporaryDirectory() as dossier, patch(
            "main.HISTORIQUE_DEMO", Path(dossier) / "demo.sqlite3"
        ), TestClient(app) as client:
            chemin = f"/api/v1/fraude/analyze?session_demo={uuid4()}"
            premiere = client.post(chemin, json=FSE_DEMO[0]).json()
            doublon = client.post(chemin, json=FSE_DEMO[2]).json()
            rejeu = client.post(chemin, json=FSE_DEMO[0]).json()
            conflit = client.post(chemin, json={**FSE_DEMO[0], "base_tnr": 160})

        self.assertEqual(premiere["statut"], "OK")
        self.assertEqual(doublon["statut"], "ALERTE")
        self.assertFalse(doublon["controles"]["double_facturation"])
        self.assertEqual(doublon["fse_precedentes"], [FSE_DEMO[0]["fse_id"]])
        self.assertEqual(rejeu, {**premiere, "rejouee": True})
        self.assertEqual(conflit.status_code, 409)

    def test_frequence_compte_les_consultations_distinctes(self):
        with TemporaryDirectory() as dossier, patch(
            "main.HISTORIQUE_DEMO", Path(dossier) / "demo.sqlite3"
        ), TestClient(app) as client:
            chemin = f"/api/v1/fraude/analyze?session_demo={uuid4()}"
            indices = (0, 0, 2, 4, 5)
            reponses = [client.post(chemin, json=FSE_DEMO[i]) for i in indices]

        self.assertEqual([r.status_code for r in reponses], [200] * len(indices))
        premiere, rejeu, doublon, deuxieme, troisieme = [r.json() for r in reponses]
        self.assertTrue(rejeu["rejouee"])
        self.assertFalse(doublon["controles"]["double_facturation"])
        self.assertIsNone(doublon["controles"]["frequence"])
        for nombre, resultat in enumerate((premiere, deuxieme, troisieme), start=1):
            self.assertEqual(resultat["frequences"][0]["nombre"], nombre)
            self.assertTrue(resultat["controles"]["double_facturation"])
            self.assertEqual(resultat["controles"]["frequence"], nombre <= 2)
        self.assertEqual(troisieme["statut"], "ALERTE")
        mesure = troisieme["frequences"][0]
        self.assertEqual(mesure["seuil"], 2)
        self.assertEqual(mesure["jours"], 7)
        self.assertEqual(mesure["fse_comptees"], [FSE_DEMO[i]["fse_id"] for i in (0, 4, 5)])

    def test_rejouer_fse_recalcule_la_frequence_apres_un_ajout_tardif(self):
        with TemporaryDirectory() as dossier, patch(
            "main.HISTORIQUE_DEMO", Path(dossier) / "demo.sqlite3"
        ), TestClient(app) as client:
            chemin = f"/api/v1/fraude/analyze?session_demo={uuid4()}"
            indices = (0, 5, 4, 5, 5)
            reponses = [client.post(chemin, json=FSE_DEMO[i]) for i in indices]

        self.assertEqual([r.status_code for r in reponses], [200] * len(indices))
        _, avant, _, apres, second_rejeu = [r.json() for r in reponses]
        self.assertEqual(avant["statut"], "OK")
        self.assertEqual(avant["frequences"][0]["nombre"], 2)
        self.assertEqual(apres["statut"], "ALERTE")
        self.assertFalse(apres["controles"]["frequence"])
        self.assertTrue(apres["rejouee"])
        self.assertEqual(apres["frequences"][0]["nombre"], 3)
        self.assertEqual(apres, second_rejeu)

    def test_validite_inpe_a_la_date_des_soins(self):
        with TestClient(app) as client:
            dernier_jour = client.post("/api/v1/fraude/analyze", json=FSE_DEMO[5])
            apres_expiration = client.post("/api/v1/fraude/analyze", json=FSE_DEMO[6])

        self.assertEqual(dernier_jour.status_code, 200)
        self.assertEqual(apres_expiration.status_code, 200)
        self.assertEqual(dernier_jour.json()["statut"], "OK")
        self.assertTrue(dernier_jour.json()["controles"]["validite_inpe"])
        resultat = apres_expiration.json()
        self.assertEqual(resultat["statut"], "ALERTE")
        self.assertEqual(resultat["inpe_valide_jusqu_au"], "2026-11-23")
        self.assertTrue(resultat["controles"]["praticien"])
        self.assertTrue(resultat["controles"]["date"])
        self.assertFalse(resultat["controles"]["validite_inpe"])

    def test_inpe_inconnu_reste_a_verifier(self):
        with patch("main.rechercher_validite_inpe_simulee", return_value=None), TestClient(app) as client:
            reponse = client.post("/api/v1/fraude/analyze", json=EXEMPLE_FSE)

        self.assertEqual(reponse.status_code, 200)
        self.assertEqual(reponse.json()["statut"], "CONTROLE_NON_EFFECTUE")
        self.assertIsNone(reponse.json()["controles"]["validite_inpe"])

    def test_le_dpi_est_consulte_apres_accord(self):
        from external_clients import rechercher_consultations_simulees

        with patch(
            "main.rechercher_consultations_simulees",
            wraps=rechercher_consultations_simulees,
        ) as dpi, TestClient(app) as client:
            reponse = client.post("/api/v1/fraude/analyze", json=EXEMPLE_FSE)

        self.assertEqual(reponse.status_code, 200)
        self.assertEqual(reponse.json()["statut"], "OK")
        self.assertTrue(reponse.json()["controles"]["consentement_dpi"])
        dpi.assert_called_once()

    def test_refus_ou_accord_inconnu_empeche_la_consultation(self):
        with patch("main.rechercher_consultations_simulees") as dpi, TestClient(app) as client:
            for fse, accord in (
                (FSE_DEMO[7], False),
                ({**EXEMPLE_FSE, "ins": "INS-DEMO-INCONNU"}, None),
            ):
                with self.subTest(accord=accord):
                    reponse = client.post(
                        "/api/v1/fraude/analyze?inclure_trace=true", json=fse
                    )
                    self.assertEqual(reponse.status_code, 200)
                    analyse = reponse.json()
                    self.assertEqual(analyse["statut"], "CONTROLE_NON_EFFECTUE")
                    self.assertIs(analyse["controles"]["consentement_dpi"], accord)
                    self.assertIsNone(analyse["controles"]["patient"])
                    self.assertNotIn("consultations_dpi", analyse)
            dpi.assert_not_called()

    def test_apres_un_refus_le_rejeu_masque_la_trace_precedente(self):
        with TemporaryDirectory() as dossier, patch(
            "main.HISTORIQUE_DEMO", Path(dossier) / "demo.sqlite3"
        ), TestClient(app) as client:
            chemin = f"/api/v1/fraude/analyze?session_demo={uuid4()}"
            initiale = client.post(chemin, json=EXEMPLE_FSE).json()
            with patch("main.rechercher_consentement_dpi_simule", return_value=False):
                rejouee = client.post(chemin, json=EXEMPLE_FSE).json()

        self.assertTrue(initiale["consultations_dpi"])
        self.assertTrue(rejouee["rejouee"])
        self.assertEqual(rejouee["statut"], "CONTROLE_NON_EFFECTUE")
        self.assertNotIn("consultations_dpi", rejouee)

    def test_fse_sans_actes_refusee(self):
        with TestClient(app) as client:
            reponse = client.post(
                "/api/v1/fraude/analyze", json={**EXEMPLE_FSE, "actes_ngap": []}
            )
        self.assertEqual(reponse.status_code, 422)

    def test_documentation_avec_fse_exemple(self):
        with TestClient(app) as client:
            self.assertEqual(client.get("/docs").status_code, 200)
            schema = client.get("/openapi.json").json()
        corps = schema["paths"]["/api/v1/fraude/analyze"]["post"]["requestBody"]
        exemple = corps["content"]["application/json"]["schema"]["examples"][0]
        self.assertEqual(exemple, EXEMPLE_FSE)
