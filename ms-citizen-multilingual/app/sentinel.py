"""Read-only HTTP adapter for the public Pharmacy Sentinel API."""

from __future__ import annotations

import json
import logging
from datetime import datetime, timezone
from typing import Any, Protocol
from urllib.error import HTTPError, URLError
from urllib.parse import urlencode
from urllib.request import Request, urlopen

import httpx

from .config import get_settings
from .pharmacy_referentials import PHARMACY_REFERENTIALS

logger = logging.getLogger(__name__)


class SentinelUnavailable(RuntimeError):
    """Sentinel could not provide a valid response within the configured timeout."""


class SentinelIntegrationError(RuntimeError):
    """The private pharmacy integration request could not be forwarded."""


class SentinelAdapter(Protocol):
    def pharmacies(
        self,
        province_code: str | None = None,
        medication_id: str | None = None,
        on_duty: bool = False,
        at: datetime | None = None,
    ) -> list[dict[str, Any]]: ...

    def medications(self, query: str) -> list[dict[str, Any]]: ...

    def alerts(
        self, language: str | None = None, province_code: str | None = None
    ) -> list[dict[str, Any]]: ...

    def submit_pharmacy_integration_request(self, payload: dict[str, Any]) -> dict[str, Any] | None: ...


class PharmacySentinelClient:
    """Calls Sentinel's unauthenticated, read-only public endpoints."""

    def __init__(self, base_url: str, timeout_seconds: float = 3.0) -> None:
        self.base_url = base_url.rstrip("/")
        self.timeout_seconds = timeout_seconds

    def _get(
        self,
        path: str,
        params: dict[str, str] | None = None,
        headers: dict[str, str] | None = None,
    ) -> list[dict[str, Any]]:
        url = f"{self.base_url}{path}"
        if params:
            url = f"{url}?{urlencode(params)}"
        request_headers = {"Accept": "application/json"}
        if headers:
            request_headers.update(headers)
        request = Request(url, headers=request_headers)
        try:
            with urlopen(request, timeout=self.timeout_seconds) as response:
                payload = json.loads(response.read().decode("utf-8"))
        except (HTTPError, URLError, TimeoutError, OSError, UnicodeDecodeError, json.JSONDecodeError) as exc:
            logger.warning("Pharmacy Sentinel request failed (%s)", type(exc).__name__)
            raise SentinelUnavailable("Pharmacy Sentinel is unavailable") from exc

        if not isinstance(payload, list) or any(not isinstance(row, dict) for row in payload):
            logger.warning("Pharmacy Sentinel returned an unexpected response for %s", path)
            raise SentinelUnavailable("Pharmacy Sentinel returned an invalid response")
        return payload

    def pharmacies(
        self,
        province_code: str | None = None,
        medication_id: str | None = None,
        on_duty: bool = False,
        at: datetime | None = None,
    ) -> list[dict[str, Any]]:
        params: dict[str, str] = {}
        if province_code:
            params["province_code"] = province_code
        if on_duty:
            params["on_duty"] = "true"
        if at is not None:
            params["at"] = at.isoformat()
        offices = self._get("/api/v1/sentinel/public/pharmacies", params)
        normalized = [
            {
                "pharmacy_id": row.get("pharmacy_id"),
                "name": row.get("name"),
                "address": row.get("address"),
                "province_code": row.get("province_code"),
                "latitude": row.get("latitude"),
                "longitude": row.get("longitude"),
                "is_on_duty": row.get("is_on_duty"),
                "is_open_now": row.get("is_open_now"),
                "duty_until": row.get("duty_until"),
                "opening_hours": row.get("opening_hours"),
                "is_available": None,
                "availability_last_updated_at": None,
            }
            for row in offices
        ]
        if not medication_id:
            return normalized

        provinces = {row["province_code"] for row in normalized if row.get("province_code")}
        availability: dict[str, dict[str, Any]] = {}
        if province_code:
            provinces = {province_code}
        for code in provinces:
            rows = self._get(
                "/api/v1/sentinel/public/availability",
                {"medication_id": medication_id, "province_code": code},
            )
            for row in rows:
                pharmacy_id = row.get("pharmacy_id")
                if pharmacy_id:
                    availability[str(pharmacy_id)] = row

        result: list[dict[str, Any]] = []
        for office in normalized:
            available = availability.get(str(office["pharmacy_id"]))
            if not available:
                continue
            office["is_available"] = True
            office["availability_last_updated_at"] = available.get("availability_last_updated_at")
            result.append(office)
        return result

    def medications(self, query: str) -> list[dict[str, Any]]:
        return self._get("/api/v1/sentinel/public/medications", {"query": query})

    def alerts(
        self, language: str | None = None, province_code: str | None = None
    ) -> list[dict[str, Any]]:
        """Read reviewed Sentinel shortage candidates and publish a citizen view.

        Sentinel deliberately exposes only region-level, escalated candidates.
        This adapter performs the server-to-server authentication, expands a
        region to the citizen portal's province codes, and localises the public
        wording without exposing an office, pharmacist, sector, or report count.
        """
        settings = get_settings()
        if not settings.pharmacy_sentinel_api_token:
            logger.warning("Pharmacy Sentinel alert token is not configured")
            return []

        requested_language = _supported_language(language)
        candidates = self._get(
            settings.pharmacy_sentinel_alert_candidates_path,
            {"limit": "100"},
            {"Authorization": f"Bearer {settings.pharmacy_sentinel_api_token}"},
        )

        alerts: list[dict[str, Any]] = []
        for candidate in candidates:
            region_code = str(candidate.get("region_code") or "").strip()
            if not region_code:
                continue
            provinces = _provinces_for_region(region_code)
            if province_code:
                provinces = tuple(
                    code for code in provinces if code.upper() == province_code.upper()
                )
                if not provinces:
                    continue
            if not provinces:
                # Keep an unknown region visible in the unfiltered feed. A
                # future referential update can add its province expansion.
                provinces = (None,)

            medication = str(
                candidate.get("medication_name")
                or candidate.get("medication_code")
                or "ce médicament"
            ).strip()
            candidate_type = str(candidate.get("type") or "LOW_STOCK_CLUSTER").upper()
            severity = "CRITICAL" if candidate_type == "OUT_OF_STOCK_CLUSTER" else "WARNING"
            region_name = _region_name(region_code, requested_language)
            title, message = _localize_alert(
                candidate_type, medication, region_name, requested_language
            )
            detected_at = candidate.get("detected_at") or datetime.now(timezone.utc).isoformat()
            source_id = str(candidate.get("alert_id") or f"{region_code}:{medication}")
            for province in provinces:
                scope = province or _normalise_region(region_code)
                alerts.append(
                    {
                        "alert_id": f"sentinel:{source_id}:{scope}:{requested_language}",
                        "title": title,
                        "message": message,
                        "language": requested_language,
                        "province_code": province,
                        "severity": severity,
                        "published_at": detected_at,
                    }
                )
        return alerts

    def submit_pharmacy_integration_request(self, payload: dict[str, Any]) -> dict[str, Any]:
        settings = get_settings()
        if not settings.pharmacy_sentinel_api_token:
            raise SentinelIntegrationError("Sentinel integration token is not configured")
        url = f"{self.base_url}{settings.pharmacy_sentinel_request_path}"
        headers = {
            "Accept": "application/json",
            "Content-Type": "application/json",
            "Idempotency-Key": str(payload["externalRequestId"]),
            # Use a dedicated opaque integration header.  The Pharmacy API also
            # serves JWT-protected routes, so sending this shared token as an
            # Authorization bearer token would make Spring Security try to
            # decode it as a JWT before the integration controller can verify it.
            "X-Pharmacy-Integration-Token": settings.pharmacy_sentinel_api_token,
        }
        try:
            response = httpx.post(url, json=payload, headers=headers, timeout=self.timeout_seconds)
        except httpx.HTTPError as exc:
            raise SentinelIntegrationError("Sentinel request failed") from exc
        if response.status_code != 202:
            raise SentinelIntegrationError(f"Sentinel returned HTTP {response.status_code}")
        try:
            data = response.json()
        except ValueError as exc:
            raise SentinelIntegrationError("Sentinel returned an invalid acceptance response") from exc
        request_id = data.get("requestId") if isinstance(data, dict) else None
        if not isinstance(data, dict) or data.get("status") != "PENDING_REVIEW" or not isinstance(request_id, str) or not request_id.strip():
            raise SentinelIntegrationError("Sentinel returned an invalid acceptance response")
        return {"accepted": True, "status": "PENDING_SENTINEL_REVIEW", "sentinelRequestId": request_id}


class NullSentinelAdapter:
    """Explicitly disabled adapter for local/offline demos."""

    def pharmacies(
        self,
        province_code: str | None = None,
        medication_id: str | None = None,
        on_duty: bool = False,
        at: datetime | None = None,
    ) -> list[dict[str, Any]]:
        del province_code, medication_id, on_duty, at
        return []

    def medications(self, query: str) -> list[dict[str, Any]]:
        return []

    def alerts(
        self, language: str | None = None, province_code: str | None = None
    ) -> list[dict[str, Any]]:
        return []

    def submit_pharmacy_integration_request(self, payload: dict[str, Any]) -> dict[str, Any] | None:
        del payload
        return None


_SUPPORTED_LANGUAGES = {"fr", "ar", "darija", "zgh"}


def _normalise_region(value: str) -> str:
    return value.strip().upper().replace("_", "-")


# Sentinel reports the administrative region while the citizen portal filters
# subscriptions by province. Keep the expansion in one place until both teams
# consume the same official territorial referential.
_REGION_PROVINCES: dict[str, tuple[str, ...]] = {
    _normalise_region(region["code"]): tuple(
        str(province["code"]) for province in region.get("provinces", ())
    )
    for region in PHARMACY_REFERENTIALS
}

_REGION_NAMES: dict[str, dict[str, str]] = {
    "RABAT-SALE-KENITRA": {
        "fr": "Rabat-Salé-Kénitra",
        "ar": "الرباط سلا القنيطرة",
        "darija": "الرباط سلا القنيطرة",
        "zgh": "ⵕⵕⴱⴰⵟ ⵙⵍⴰ ⵍⵇⵏⵉⵟⵔⴰ",
    },
    "TANGER-TETOUAN-AL-HOCEIMA": {
        "fr": "Tanger-Tétouan-Al Hoceïma",
        "ar": "طنجة تطوان الحسيمة",
        "darija": "طنجة تطوان الحسيمة",
        "zgh": "ⵟⴰⵏⵊⴰ ⵜⵉⵟⵟⴰⵡⴰⵏ ⵍⵃⵓⵙⵉⵎⴰ",
    },
    "CASABLANCA-SETTAT": {
        "fr": "Casablanca-Settat",
        "ar": "الدار البيضاء سطات",
        "darija": "كازا سطات",
        "zgh": "ⴰⵏⴼⴰ ⵙⵟⴰⵜ",
    },
    "FES-MEKNES": {
        "fr": "Fès-Meknès",
        "ar": "فاس مكناس",
        "darija": "فاس مكناس",
        "zgh": "ⴼⴰⵙ ⵎⴽⵏⴰⵙ",
    },
    "MARRAKECH-SAFI": {
        "fr": "Marrakech-Safi",
        "ar": "مراكش آسفي",
        "darija": "مراكش آسفي",
        "zgh": "ⵎⵕⵕⴰⴽⵛ ⵙⴰⴼⵉ",
    },
}


def _supported_language(language: str | None) -> str:
    value = (language or "fr").strip().lower()
    return value if value in _SUPPORTED_LANGUAGES else "fr"


def _provinces_for_region(region_code: str) -> tuple[str, ...]:
    return _REGION_PROVINCES.get(_normalise_region(region_code), ())


def _region_name(region_code: str, language: str) -> str:
    names = _REGION_NAMES.get(_normalise_region(region_code))
    return (names or {}).get(language) or (names or {}).get("fr") or region_code


def _localize_alert(
    candidate_type: str, medication: str, region: str, language: str
) -> tuple[str, str]:
    complete_shortage = candidate_type == "OUT_OF_STOCK_CLUSTER"
    if language == "ar":
        if complete_shortage:
            return (
                f"تنبيه: انقطاع {medication}",
                f"تم رصد انقطاع جهوي في {medication} بمنطقة {region}. يرجى التحقق من التوفر لدى صيدلية أو مهني صحي.",
            )
        return (
            f"تنبيه: ضغط على مخزون {medication}",
            f"مخزون {medication} تحت الضغط في منطقة {region}. يرجى التحقق من التوفر لدى صيدلية.",
        )
    if language == "darija":
        if complete_shortage:
            return (
                f"تنبيه: كاين خصاص فـ {medication}",
                f"تسجلات واحد الحالة ديال الخصاص الجهوي فـ {medication} فـ {region}. تأكد من التوفر عند الصيدلية ولا عند مهني الصحة.",
            )
        return (
            f"تنبيه: مخزون {medication} ناقص",
            f"مخزون {medication} ولى محدود فـ {region}. تأكد من التوفر عند الصيدلية.",
        )
    if language == "zgh":
        if complete_shortage:
            return (
                f"ⵜⴰⵏⵉⵡⵜ: ⵓⵍⴰⵛ {medication}",
                f"ⵜⵣⵔⵉ ⵜⵏⵇⵙⴰ ⵜⴰⵎⴰⵔⴰⵡⵜ ⵏ {medication} ⴳ {region}. ⵙⵇⵙⴰ ⴳ ⵜⵙⵏⴰⵔⵜ.",
            )
        return (
            f"ⵜⴰⵏⵉⵡⵜ: ⵜⵏⵇⵙⴰ ⵏ {medication}",
            f"ⵜⵏⵇⵙⴰ ⵏ {medication} ⴳ {region}. ⵙⵇⵙⴰ ⴳ ⵜⵙⵏⴰⵔⵜ.",
        )
    if complete_shortage:
        return (
            f"Rupture régionale : {medication}",
            f"Une rupture régionale de {medication} a été détectée dans {region}. Vérifiez la disponibilité auprès d'une pharmacie ou d'un professionnel de santé.",
        )
    return (
        f"Tension régionale : {medication}",
        f"La disponibilité de {medication} est sous tension dans {region}. Vérifiez la disponibilité auprès d'une pharmacie.",
    )
