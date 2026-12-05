"""Historique transactionnel des soumissions locales et Kafka."""

import hashlib
import json
from datetime import date, timedelta
from stockage import DestinationHistorique, RequetesHistorique, transaction_historique


JOURS_FREQUENCE_DEMO = 7
SEUIL_FREQUENCE_DEMO = 2


class ReferenceFSEReutilisee(ValueError):
    """La référence a déjà été soumise avec un autre contenu."""


class IdentifiantEvenementReutilise(ValueError):
    """Un identifiant d’événement a été réutilisé pour une autre FSE."""


def actualiser_frequence(
    base: RequetesHistorique,
    session: str,
    fse: dict,
    actes: set[str],
    reponse: dict,
) -> None:
    fin = date.fromisoformat(fse["date_soin"])
    debut = fin - timedelta(days=JOURS_FREQUENCE_DEMO - 1)
    debut_iso, fin_iso = debut.isoformat(), fin.isoformat()
    mesures = []

    for acte in sorted(actes):
        precedentes = base.execute(
            """SELECT fse_id FROM acte_frequence
               WHERE session=? AND ins=? AND praticien=? AND acte=?
                 AND date_soin BETWEEN ? AND ?
               ORDER BY date_soin, fse_id""",
            (session, fse["ins"], fse["inpe_praticien"], acte, debut_iso, fin_iso),
        )
        references = [ligne[0] for ligne in precedentes]
        mesures.append({
            "acte": acte,
            "nombre": len(references),
            "seuil": SEUIL_FREQUENCE_DEMO,
            "jours": JOURS_FREQUENCE_DEMO,
            "debut": debut_iso,
            "fin": fin_iso,
            "fse_comptees": references,
        })

    conforme = all(mesure["nombre"] <= mesure["seuil"] for mesure in mesures)
    reponse["frequences"] = mesures
    reponse["controles"]["frequence"] = conforme
    if not conforme:
        reponse["statut"] = "ALERTE"
        reponse["motif"] = "Fréquence des consultations à vérifier."


def enregistrer_controle(
    destination: DestinationHistorique, session: str, fse: dict, reponse: dict, consultation: str | None,
    *, event_id: str | None = None, dispensation: str | None = None,
) -> dict:
    contenu = json.dumps(fse, sort_keys=True).encode("utf-8")
    empreinte = hashlib.sha256(contenu).hexdigest()
    fse_id = fse["fse_id"]
    actes = set(fse.get("actes_ngap", []))

    with transaction_historique(destination, session) as base:
        if event_id is not None:
            deja_livre = base.execute(
                """SELECT s.empreinte, s.resultat
                   FROM evenement_fse AS e
                   JOIN soumission AS s ON s.session=e.session AND s.fse_id=e.fse_id
                   WHERE e.session=? AND e.event_id=?""",
                (session, event_id),
            ).fetchone()
            if deja_livre:
                if deja_livre[0] != empreinte:
                    raise IdentifiantEvenementReutilise(event_id)
                resultat = (
                    json.loads(deja_livre[1])
                    if reponse["controles"].get("consentement_dpi") is True
                    else reponse
                )
                return {**resultat, "rejouee": True}
            base.execute(
                "INSERT INTO evenement_fse VALUES (?, ?, ?)",
                (session, event_id, fse_id),
            )

        precedent = base.execute(
            "SELECT empreinte, resultat FROM soumission WHERE session=? AND fse_id=?",
            (session, fse_id),
        ).fetchone()
        if precedent:
            if precedent[0] != empreinte:
                raise ReferenceFSEReutilisee(fse_id)
            if reponse["controles"].get("consentement_dpi") is not True:
                return {**reponse, "rejouee": True}
            reponse_precedente = json.loads(precedent[1])
            if reponse_precedente["controles"].get("frequence") is not None:
                actualiser_frequence(base, session, fse, actes, reponse_precedente)
            return {**reponse_precedente, "rejouee": True}

        if dispensation:
            precedente = base.execute(
                "SELECT fse_id FROM acte_facture WHERE session=? AND consultation=? AND acte=?",
                (session, dispensation, "MedicationDispense"),
            ).fetchone()
            reponse["controles"]["double_facturation"] = precedente is None
            if precedente:
                reponse["fse_precedentes"] = [precedente[0]]
                reponse["statut"] = "ALERTE"
                reponse["motif"] = "Cette dispensation a déjà été facturée."
            else:
                base.execute(
                    "INSERT INTO acte_facture VALUES (?, ?, ?, ?)",
                    (session, dispensation, "MedicationDispense", fse_id),
                )
        elif consultation and reponse["statut"] == "OK":
            lignes = base.execute(
                "SELECT acte, fse_id FROM acte_facture WHERE session=? AND consultation=?",
                (session, consultation),
            )
            doublons = sorted({reference for acte, reference in lignes if acte in actes})
            reponse["controles"]["double_facturation"] = not doublons
            if doublons:
                reponse["fse_precedentes"] = doublons
                reponse["statut"] = "ALERTE"
                reponse["motif"] = "Acte déjà facturé pour cette consultation."
            else:
                base.executemany(
                    "INSERT INTO acte_facture VALUES (?, ?, ?, ?)",
                    ((session, consultation, acte, fse_id) for acte in actes),
                )
                base.executemany(
                    """INSERT INTO acte_frequence
                       (session, ins, praticien, acte, date_soin, consultation, fse_id)
                       VALUES (?, ?, ?, ?, ?, ?, ?)""",
                    (
                        (session, fse["ins"], fse["inpe_praticien"], acte,
                         fse["date_soin"], consultation, fse_id)
                        for acte in actes
                    ),
                )
                actualiser_frequence(base, session, fse, actes, reponse)

        base.execute(
            "INSERT INTO soumission VALUES (?, ?, ?, ?)",
            (session, fse_id, empreinte, json.dumps(reponse)),
        )
        return reponse
