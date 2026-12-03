from fastapi import APIRouter, HTTPException

from app.config import REGIONS
from app.database import get_read_connection
from app.quality.report import build_report
from app.quality.stats import build_stats

router = APIRouter(tags=["quality"])


@router.get("/quality/reports")
def quality_reports(region: str | None = None):
    if region is not None and region not in REGIONS:
        raise HTTPException(status_code=404, detail="Région inconnue")
    with get_read_connection() as conn:
        return build_report(conn, [region] if region else None)


@router.get("/stats")
def stats():
    with get_read_connection() as conn:
        return build_stats(conn)
