"""Consomme les FSE validées et enregistre leur contrôle."""

import logging
import os
from pathlib import Path
from typing import Literal
from uuid import UUID

from pydantic import AwareDatetime, BaseModel, TypeAdapter, ValidationError

from decisions import orienter_fse, publier_evenement_suivant
from external_clients import utiliser_adaptateurs_simules
from historique import IdentifiantEvenementReutilise, ReferenceFSEReutilisee
from main import FSE, ReponseAnalyse, executer_controle_fse
from pharmacie import EvenementFacturation, traiter_facturation
from stockage import DestinationHistorique, historique_configure


TOPIC_FSE = "fse.validee"
BROKERS_DEFAUT = "127.0.0.1:9092"
HISTORIQUE_KAFKA = Path(__file__).with_name(".kafka-fraude.sqlite3")
SESSION_KAFKA = "kafka.fse.validee"
SESSION_KAFKA_REELLE = "kafka.fse.validee.reel"
logger = logging.getLogger(__name__)


class EvenementFSE(BaseModel):
    event_id: UUID
    event_type: Literal["fse.validee"]
    schema_version: Literal[1]
    occurred_at: AwareDatetime
    payload: FSE


FORMAT_EVENEMENT = TypeAdapter(EvenementFSE | EvenementFacturation)


def traiter_evenement(
    evenement: EvenementFSE | EvenementFacturation, historique: DestinationHistorique,
) -> ReponseAnalyse:
    if isinstance(evenement, EvenementFacturation):
        return traiter_facturation(evenement, historique)
    return executer_controle_fse(
        evenement.payload,
        historique=historique,
        session=SESSION_KAFKA if utiliser_adaptateurs_simules() else SESSION_KAFKA_REELLE,
        event_id=str(evenement.event_id),
    )


def consommer_message(consumer, message, historique: DestinationHistorique) -> None:
    evenement = FORMAT_EVENEMENT.validate_json(message.value() or b"")
    resultat = traiter_evenement(evenement, historique)
    if isinstance(evenement, EvenementFacturation) and not utiliser_adaptateurs_simules():
        orienter_fse(
            historique, evenement.fse_id, resultat.model_dump(mode="json"),
            evenement.part_amo_remboursee,
        )
    partitions = consumer.commit(message=message, asynchronous=False)
    if any(partition.error is not None for partition in partitions):
        raise RuntimeError("Échec de la confirmation de l’offset Kafka.")
    logger.info(
        "%s %s : %s",
        evenement.event_id,
        "rejeu reconnu" if resultat.rejouee else "résultat enregistré",
        resultat.statut,
    )


def main() -> int:
    from confluent_kafka import Consumer, KafkaException, Producer

    logging.basicConfig(level=logging.INFO, format="%(levelname)s %(message)s")
    mode_simule = utiliser_adaptateurs_simules()
    sqlite_local = Path(os.getenv("FRAUDE_KAFKA_DB", str(HISTORIQUE_KAFKA)))
    historique = historique_configure(sqlite_local)
    consumer = Consumer({
        "bootstrap.servers": os.getenv("KAFKA_BOOTSTRAP_SERVERS", BROKERS_DEFAUT),
        "group.id": os.getenv("KAFKA_GROUP_ID", "ms-ia-fraude-demo"),
        "enable.auto.commit": False,
        "enable.auto.offset.store": False,
        "auto.offset.reset": "earliest",
    })
    producer = Producer({
        "bootstrap.servers": os.getenv("KAFKA_BOOTSTRAP_SERVERS", BROKERS_DEFAUT),
        "enable.idempotence": True,
        "message.timeout.ms": 5000,
    })
    try:
        consumer.subscribe([TOPIC_FSE])
        logger.info("Écoute de %s. Adaptateurs externes simulés : %s.", TOPIC_FSE, mode_simule)
        while True:
            if not mode_simule:
                try:
                    publier_evenement_suivant(historique, producer)
                except (RuntimeError, KafkaException, BufferError):
                    logger.warning("Publication Kafka différée. L’événement reste dans l’outbox.")
            message = consumer.poll(1)
            if message is None:
                continue
            if message.error():
                raise KafkaException(message.error())
            try:
                consommer_message(consumer, message, historique)
            except (ValidationError, IdentifiantEvenementReutilise, ReferenceFSEReutilisee) as erreur:
                logger.error(
                    "Message refusé (%s) à %s[%d] offset %d. Offset non confirmé.",
                    type(erreur).__name__, message.topic(), message.partition(), message.offset(),
                )
                return 1
    except KeyboardInterrupt:
        return 0
    finally:
        consumer.close()


if __name__ == "__main__":
    raise SystemExit(main())
