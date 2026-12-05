from fastapi import APIRouter, Depends, HTTPException

from app.config import REGIONS, get_role_supervision
from app.database import get_read_connection
from app.quality.report import build_report
from app.quality.stats import build_stats
from app.security.jwt_auth import require_role

router = APIRouter(tags=["quality"])


@router.get(
    "/quality/reports",
    dependencies=[Depends(require_role(get_role_supervision))],
)
def quality_reports(region: str | None = None):
    if region is not None and region not in REGIONS:
        raise HTTPException(status_code=404, detail="Région inconnue")
    with get_read_connection() as conn:
        return build_report(conn, [region] if region else None)


@router.get(
    "/stats",
    dependencies=[Depends(require_role(get_role_supervision))],
)
def stats():
    with get_read_connection() as conn:
        return build_stats(conn)
