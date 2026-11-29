from app.main import app, health
from app.models import SubscriptionCreate
from app.routers import create_subscription
from app.assistant_router import chat
from app.models import AssistantRequest


def test_health() -> None:
    response = health()
    assert response["status"] == "UP"


def test_openapi_is_available() -> None:
    paths = app.openapi()["paths"]
    assert "/api/v1/citizen/pharmacies" in paths
    assert "/api/v1/citizen/subscriptions" in paths


def test_subscription_validates_language_and_channel() -> None:
    payload = SubscriptionCreate(
        language="fr",
        province_code="TET",
        channel="email",
        destination="citizen@example.test",
    )
    response = create_subscription(payload)
    assert response.status == "PENDING_VERIFICATION"


def test_assistant_applies_health_safety_boundary() -> None:
    response = chat(AssistantRequest(message="Can you diagnose my illness?", language="fr"))
    assert response.safety_notice is True
    assert response.provider == "safety-guard"
