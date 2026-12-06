from fastapi import APIRouter, HTTPException

from app.config import REGIONS
from app.database import get_read_connection
from app.quality.report import enregistrer_rapports, lire_derniers_rapports
from app.quality.stats import build_stats

router = APIRouter(tags=["quality"])


@router.get("/quality/reports")
def quality_reports(region: str | None = None, recalculer: bool = False):
    if region is not None and region not in REGIONS:
        raise HTTPException(status_code=404, detail="Région inconnue")

    if recalculer:
        rapports = enregistrer_rapports()
        return [r for r in rapports if r["region"] == region] if region else rapports

    with get_read_connection() as conn:
        rapports = lire_derniers_rapports(conn, [region] if region else None)

    if not rapports:
        rapports = enregistrer_rapports()
        return [r for r in rapports if r["region"] == region] if region else rapports

    return rapports


@router.get("/stats")
def stats():
    with get_read_connection() as conn:
        return build_stats(conn)
