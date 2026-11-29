from datetime import datetime
from enum import StrEnum

from pydantic import BaseModel, ConfigDict, Field


class SupportedLanguage(StrEnum):
    AR = "ar"
    DARIJA = "darija"
    AMAZIGH = "zgh"
    FR = "fr"


class PharmacySummary(BaseModel):
    model_config = ConfigDict(extra="forbid")

    pharmacy_id: str
    name: str
    address: str
    province_code: str
    latitude: float | None = None
    longitude: float | None = None
    is_on_duty: bool = False
    availability_last_updated_at: datetime | None = None


class MedicationSummary(BaseModel):
    medication_id: str
    display_name: str
    active_ingredient: str | None = None
    form: str | None = None
    prescription_required: bool | None = None


class AlertSummary(BaseModel):
    alert_id: str
    title: str
    message: str
    language: SupportedLanguage
    province_code: str | None = None
    severity: str
    published_at: datetime


class SubscriptionCreate(BaseModel):
    language: SupportedLanguage
    province_code: str = Field(min_length=2, max_length=32)
    channel: str = Field(pattern="^(web|sms|email|push)$")
    destination: str = Field(min_length=3, max_length=255)


class SubscriptionResponse(BaseModel):
    subscription_id: str
    status: str
    consent_recorded_at: datetime


class AssistantRequest(BaseModel):
    message: str = Field(min_length=1, max_length=2000)
    language: SupportedLanguage = SupportedLanguage.FR


class AssistantResponse(BaseModel):
    message: str
    provider: str
    grounded: bool
    safety_notice: bool = False

