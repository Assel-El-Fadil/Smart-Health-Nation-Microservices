"""Contrôle de cohérence d'une consultation selon le contrat DPI proposé par G4."""

from typing import Literal, TypedDict


class ResultatControle(TypedDict):
    statut: Literal["OK", "ALERTE", "CONTROLE_NON_EFFECTUE"]
    motif: str


def comparer_consultation(fse: dict, consultation: dict) -> dict[str, bool | None]:
    """Retourne le résultat de chaque comparaison sur une même consultation."""
    patient = consultation.get("subject", {}).get("reference")
    debut = consultation.get("period", {}).get("start")
    praticiens = {
        participant.get("individual", {}).get("identifier", {}).get("value")
        for participant in consultation.get("participant", [])
    }
    praticiens.discard(None)
    actes_realises = consultation.get("actes_ngap_realises")
    return {
        "patient": patient == f"Patient/{fse['ins']}" if patient else None,
        "praticien": fse["inpe_praticien"] in praticiens if praticiens else None,
        "date": debut.partition("T")[0] == fse["date_soin"] if debut else None,
        "actes": set(fse["actes_ngap"]).issubset(actes_realises)
        if actes_realises is not None
        else None,
    }


def verifier_consultation(fse: dict, recherche_dpi: dict | None) -> ResultatControle:
    """Compare une FSE validée à un Bundle Encounter, ou à None si l'accès a échoué."""
    if recherche_dpi is None:
        return {
            "statut": "CONTROLE_NON_EFFECTUE",
            "motif": "DPI indisponible ou accès refusé",
        }

    if (
        recherche_dpi.get("resourceType") != "Bundle"
        or recherche_dpi.get("type") != "searchset"
        or not fse["actes_ngap"]
    ):
        return {
            "statut": "CONTROLE_NON_EFFECTUE",
            "motif": "Données insuffisantes pour vérifier la consultation",
        }

    # Une page suivante ou des données cliniques incomplètes ne prouvent pas l'absence d'un acte.
    recherche_incomplete = any(
        lien.get("relation") == "next" for lien in recherche_dpi.get("link", [])
    )
    for entree in recherche_dpi.get("entry", []):
        consultation = entree.get("resource", {})
        if consultation.get("resourceType") != "Encounter":
            continue

        controles = comparer_consultation(fse, consultation)
        if False in (controles[key] for key in ("patient", "date", "praticien")):
            continue
        if None in controles.values():
            recherche_incomplete = True
            continue
        if controles["actes"]:
            return {
                "statut": "OK",
                "motif": "Consultation correspondante trouvée dans le DPI",
            }

    if recherche_incomplete:
        return {
            "statut": "CONTROLE_NON_EFFECTUE",
            "motif": "La recherche dans le DPI est incomplète",
        }

    return {
        "statut": "ALERTE",
        "motif": "Consultation facturée sans trace correspondante dans le DPI",
    }
