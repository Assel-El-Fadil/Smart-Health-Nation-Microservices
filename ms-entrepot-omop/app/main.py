from fastapi import FastAPI

from app.routers.ingest import router as ingest_router
from app.routers.quality import router as quality_router

app = FastAPI(title="ms-entrepot-omop")


@app.get("/health")
def health():
    return {"status": "ok", "service": "ms-entrepot-omop"}


# Chaque dev ajoute ses routes dans son propre APIRouter (app/routers/)
# puis une ligne app.include_router(...) ici.
app.include_router(ingest_router)   # Dev 3 : POST /ingest/fhir
app.include_router(quality_router)  # Dev 4 : GET /quality/reports, /stats
