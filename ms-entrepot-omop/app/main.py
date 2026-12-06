import logging
from contextlib import asynccontextmanager

from apscheduler.schedulers.background import BackgroundScheduler
from fastapi import FastAPI

from app.config import get_collecte_intervalle_min, get_sources_stats
from app.routers.ingest import router as ingest_router
from app.routers.quality import router as quality_router
from app.services.collecte import collecter_toutes

logger = logging.getLogger(__name__)


def _executer_collecte_securisee() -> None:
    """Exécute collecter_toutes() en capturant toute exception pour ne pas stopper le planificateur."""
    try:
        collecter_toutes()
    except Exception:
        logger.exception("Erreur inattendue lors de la collecte planifiée.")


@asynccontextmanager
async def lifespan(app: FastAPI):
    scheduler: BackgroundScheduler | None = None
    if get_sources_stats():
        scheduler = BackgroundScheduler()
        scheduler.add_job(
            _executer_collecte_securisee,
            trigger="interval",
            minutes=get_collecte_intervalle_min(),
            id="collecte_periodique",
            max_instances=1,
            coalesce=True,
        )
        scheduler.start()
        logger.info("Planificateur de collecte démarré (intervalle: %d min).", get_collecte_intervalle_min())
    app.state.scheduler = scheduler
    try:
        yield
    finally:
        if scheduler is not None:
            scheduler.shutdown(wait=False)
            logger.info("Planificateur de collecte arrêté.")


app = FastAPI(title="ms-entrepot-omop", lifespan=lifespan)


@app.get("/health")
def health():
    return {"status": "ok", "service": "ms-entrepot-omop"}


# Chaque dev ajoute ses routes dans son propre APIRouter (app/routers/)
# puis une ligne app.include_router(...) ici.
app.include_router(ingest_router)   # Dev 3 : POST /ingest/fhir
app.include_router(quality_router)  # Dev 4 : GET /quality/reports, /stats
