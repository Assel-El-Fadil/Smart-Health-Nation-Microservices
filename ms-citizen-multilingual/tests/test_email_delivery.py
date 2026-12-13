import re
from collections.abc import Iterator

import pytest
from fastapi.testclient import TestClient

from app.config import get_settings
from app.container import reset_container
from app.email import smtplib
from app.main import app


class FakeSMTP:
    sent: list[object] = []

    def __init__(self, host: str, port: int, timeout: float) -> None:
        self.host = host
        self.port = port
        self.timeout = timeout

    def __enter__(self) -> "FakeSMTP":
        return self

    def __exit__(self, exc_type, exc, traceback) -> None:
        return None

    def ehlo(self) -> None:
        return None

    def starttls(self, *, context) -> None:
        return None

    def login(self, username: str, password: str) -> None:
        assert username == "smtp-user"
        assert password == "smtp-password"

    def send_message(self, message) -> None:
        self.sent.append(message)


@pytest.fixture()
def client(monkeypatch: pytest.MonkeyPatch) -> Iterator[TestClient]:
    monkeypatch.setenv("AI_PROVIDER", "local-fallback")
    monkeypatch.setenv("DATABASE_URL", "")
    monkeypatch.setenv("EMBEDDING_PROVIDER", "hashing")
    monkeypatch.setenv("NOTIFICATION_PROVIDER_MODE", "smtp")
    monkeypatch.setenv("SMTP_HOST", "smtp.example.test")
    monkeypatch.setenv("SMTP_PORT", "587")
    monkeypatch.setenv("SMTP_USERNAME", "smtp-user")
    monkeypatch.setenv("SMTP_PASSWORD", "smtp-password")
    monkeypatch.setenv("SMTP_FROM_EMAIL", "no-reply@example.test")
    monkeypatch.setenv("SMTP_USE_TLS", "true")
    get_settings.cache_clear()
    reset_container()
    FakeSMTP.sent.clear()
    monkeypatch.setattr(smtplib, "SMTP", FakeSMTP)
    with TestClient(app) as test_client:
        yield test_client
    reset_container()
    get_settings.cache_clear()


def test_email_otp_is_sent_and_never_returned_in_api(client: TestClient) -> None:
    subscription = client.post(
        "/api/v1/citizen/subscriptions",
        json={
            "language": "fr",
            "province_code": "TET",
            "channel": "email",
            "destination": "citizen@example.org",
        },
    )
    assert subscription.status_code == 201

    challenge = client.post(
        "/api/v1/citizen/subscriptions/unsubscribe",
        json={
            "province_code": "TET",
            "channel": "email",
            "destination": "citizen@example.org",
        },
    )
    assert challenge.status_code == 201
    payload = challenge.json()
    assert payload["delivery"] == "email"
    assert payload["demo_code"] is None
    assert len(FakeSMTP.sent) == 1
    email = FakeSMTP.sent[0]
    assert email["To"] == "citizen@example.org"
    code = re.search(r"\b\d{6}\b", email.get_content()).group(0)

    confirmed = client.post(
        "/api/v1/citizen/subscriptions/unsubscribe/confirm",
        json={"request_id": payload["request_id"], "code": code},
    )
    assert confirmed.status_code == 200
    assert confirmed.json()["cancelled"] == 1


def test_alert_email_is_sent_for_matching_subscription(client: TestClient) -> None:
    client.post(
        "/api/v1/citizen/subscriptions",
        json={
            "language": "fr",
            "province_code": "TET",
            "channel": "email",
            "destination": "citizen@example.org",
        },
    )
    response = client.post(
        "/api/v1/citizen/channels/notifications",
        json={
            "alert_id": "alert-email-1",
            "province_code": "TET",
            "language": "fr",
            "title": "Rupture de test",
            "message": "Paracétamol indisponible.",
        },
    )
    assert response.status_code == 201
    assert response.json()[0]["status"] == "SENT"
    assert len(FakeSMTP.sent) == 1
