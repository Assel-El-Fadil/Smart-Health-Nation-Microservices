"""Envoie des FSE fictives au worker Kafka, sans passer par l’interface."""

import argparse
import os
from datetime import datetime, timezone
from time import monotonic, sleep
from uuid import uuid4

from external_clients import utiliser_adaptateurs_simules
from kafka_worker import BROKERS_DEFAUT, SESSION_KAFKA, TOPIC_FSE, EvenementFSE
from main import FSE_DEMO, FSE


def verifier_resultats(dsn: str, evenements: dict[str, EvenementFSE]) -> None:
    import psycopg

    etiquettes = {str(evenement.event_id): lettre for lettre, evenement in evenements.items()}
    echeance = monotonic() + 30
    with psycopg.connect(dsn, autocommit=True, connect_timeout=5) as base:
        while True:
            lignes = base.execute(
                """SELECT e.event_id, s.resultat::jsonb
                   FROM evenement_fse AS e
                   JOIN soumission AS s ON s.session=e.session AND s.fse_id=e.fse_id
                   WHERE e.session=%s AND e.event_id=ANY(%s)""",
                (SESSION_KAFKA, list(etiquettes)),
            ).fetchall()
            resultats = {etiquettes[identifiant]: resultat for identifiant, resultat in lignes}
            if len(resultats) == len(evenements):
                break
            if monotonic() >= echeance:
                manquantes = ", ".join(sorted(evenements.keys() - resultats.keys()))
                raise SystemExit(f"Analyses absentes de PostgreSQL après 30 s : {manquantes}.")
            sleep(0.5)

    attendus = {"A": "OK", "C": "ALERTE", "E": "OK", "F": "ALERTE", "G": "ALERTE", "I": "ALERTE"}
    for lettre, attendu in attendus.items():
        resultat = resultats[lettre]
        print(f"FSE {lettre} ({resultat['fse_id']}) : {resultat['statut']} — {resultat['motif']}")
        if resultat["statut"] != attendu:
            raise SystemExit(f"FSE {lettre} : statut attendu {attendu}.")

    reference_a = resultats["A"]["fse_id"]
    for lettre in ("C", "I"):
        resultat = resultats[lettre]
        if (
            resultat["controles"].get("double_facturation") is not False
            or resultat["fse_precedentes"] != [reference_a]
        ):
            raise SystemExit(f"FSE {lettre} : l’alerte doit faire référence à la FSE A.")
    controles_i = resultats["I"]["controles"]
    if not (controles_i.get("praticien") and controles_i.get("validite_inpe")):
        raise SystemExit("FSE I : le second praticien doit être reconnu et son INPE doit être valide.")

    references = [resultats[lettre]["fse_id"] for lettre in ("A", "E", "F")]
    frequences = resultats["F"]["frequences"]
    if len(frequences) != 1:
        raise SystemExit("FSE F : une seule mesure de fréquence est attendue.")
    mesure = frequences[0]
    if (
        resultats["F"]["controles"].get("frequence") is not False
        or (mesure["nombre"], mesure["seuil"], mesure["jours"]) != (3, 2, 7)
        or mesure["fse_comptees"] != references
    ):
        raise SystemExit("FSE F : seules A, E et F doivent compter (3 sur 7 jours, seuil 2).")
    print(f"Vérifié dans PostgreSQL : doublons A/C et A/I, fréquence {mesure['nombre']}/{mesure['seuil']} sur 7 jours.")


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--complet", action="store_true", help="Vérifie aussi le doublon et la fréquence dans PostgreSQL.")
    options = parser.parse_args()
    if not utiliser_adaptateurs_simules():
        parser.error("Le producteur de démonstration requiert USE_MOCK_EXTERNAL=true.")
    dsn = os.getenv("FRAUDE_DATABASE_URL")
    if options.complet and not dsn:
        parser.error("--complet nécessite FRAUDE_DATABASE_URL.")

    from confluent_kafka import Producer

    producer = Producer({
        "bootstrap.servers": os.getenv("KAFKA_BOOTSTRAP_SERVERS", BROKERS_DEFAUT),
        "enable.idempotence": True,
        "message.timeout.ms": 10000,
    })
    indices = {"A": 0, "C": 2, "E": 4, "F": 5, "G": 6, "I": 8} if options.complet else {"A": 0, "G": 6}
    evenements = {
        lettre: EvenementFSE(
            event_id=uuid4(), event_type=TOPIC_FSE, schema_version=1,
            occurred_at=datetime.now(timezone.utc), payload=FSE.model_validate(FSE_DEMO[index]),
        )
        for lettre, index in indices.items()
    }
    erreurs = []

    def confirmer(erreur, message) -> None:
        if erreur is not None:
            erreurs.append(str(erreur))

    for lettre, evenement in (*evenements.items(), ("rejeu A", evenements["A"])):
        # Utiliser la même partition pour préserver l’ordre du scénario.
        producer.produce(
            TOPIC_FSE,
            key=evenements["A"].payload.fse_id,
            value=evenement.model_dump_json(),
            on_delivery=confirmer,
        )
        print(f"{lettre} : {evenement.event_id}")
    if producer.flush(12) or erreurs:
        raise SystemExit(f"Échec de publication Kafka : {erreurs or 'délai dépassé'}")
    print(f"{len(evenements) + 1} messages publiés sur {TOPIC_FSE}, dont un rejeu.")
    if options.complet:
        verifier_resultats(dsn, evenements)


if __name__ == "__main__":
    main()
