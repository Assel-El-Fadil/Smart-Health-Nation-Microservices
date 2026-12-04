"""End-to-end citizen conversations across the seven indexed subjects.

These tests run the real endpoint with the offline provider: they describe what
the assistant does today, including the clarifications and the refusals.
"""

import re
from collections.abc import Iterator

import pytest
from fastapi.testclient import TestClient

from app.ai.understanding import looks_like_darija_latin
from app.config import get_settings
from app.container import reset_container
from app.main import app

ARABIC_RE = re.compile(r"[\u0600-\u06ff]")

ANSWER_PROVIDERS = {"local-fallback", "groq", "small-talk"}


@pytest.fixture()
def client(monkeypatch: pytest.MonkeyPatch) -> Iterator[TestClient]:
    monkeypatch.setenv("AI_PROVIDER", "local-fallback")
    monkeypatch.delenv("GROQ_API_KEY", raising=False)
    monkeypatch.setenv("DATABASE_URL", "")
    get_settings.cache_clear()
    reset_container()
    with TestClient(app) as test_client:
        yield test_client
    reset_container()
    get_settings.cache_clear()


def chat(
    client: TestClient,
    message: str,
    language: str = "fr",
    history: list[dict] | None = None,
    pending: str | None = None,
) -> dict:
    response = client.post(
        "/api/v1/citizen/assistant/chat",
        json={
            "message": message,
            "language": language,
            "history": history or [],
            "pending": pending,
        },
    )
    assert response.status_code == 200
    return response.json()


def source_ids(payload: dict) -> set[str]:
    return {source["document_id"] for source in payload["sources"]}


# --- Ambiguous alerts request -------------------------------------------------

@pytest.mark.parametrize(
    "message,language,consult,suscribe",
    [
        # A darija message keeps darija even when the interface is French, and a
        # Latin-letter question gets a Latin-letter question back.
        ("brit n3raf tanbihat", "fr", "tchof", "tchtrek"),
        ("brit n3raf les alertes", "fr", "tchof", "tchtrek"),
        ("بغيت نعرف التنبيهات", "ar", "الاطلاع", "الاشتراك"),
        ("شنو التنبيهات؟", "darija", "تشوف", "تشترك"),
    ],
)
def test_ambiguous_alerts_question_asks_read_or_subscribe(
    client: TestClient, message: str, language: str, consult: str, suscribe: str
) -> None:
    payload = chat(client, message, language)
    assert payload["provider"] == "clarify"
    assert payload["pending"] == "alerts_choice"
    assert consult in payload["message"]
    assert suscribe in payload["message"]


# --- Short confirmations ------------------------------------------------------

def test_short_yes_answers_both_read_and_subscribe(client: TestClient) -> None:
    payload = chat(
        client,
        "ah",
        "fr",
        history=[
            {"role": "user", "text": "brit n3raf tanbihat"},
            {
                "role": "assistant",
                "text": "واش بغيت تشوف التنبيهات ديال إقليمك ولا تشترك باش توصلك؟",
            },
        ],
        pending="alerts_choice",
    )
    assert payload["provider"] in ANSWER_PROVIDERS
    assert not ARABIC_RE.search(payload["message"])
    assert looks_like_darija_latin(payload["message"]), "la réponse garde la darija de l'échange"
    assert any(
        marker in payload["message"]
        for marker in ("tanbih", "tanbihat", "abonnement")
    )
    assert payload["pending"] is None


def test_short_yes_without_client_pending_is_still_understood(
    client: TestClient,
) -> None:
    # The client may not store the pending flag: the last assistant turn is the
    # clarification itself, and the answer must not ask the same question again.
    payload = chat(
        client,
        "n3am",
        "ar",
        history=[
            {"role": "user", "text": "بغيت نعرف التنبيهات"},
            {
                "role": "assistant",
                "text": "هل تريد الاطلاع على تنبيهات إقليمك أم الاشتراك لتلقيها؟",
            },
        ],
    )
    assert payload["provider"] in ANSWER_PROVIDERS
    assert payload["sources"]
    assert "التنبيهات" in payload["message"]


# --- Glued words --------------------------------------------------------------

def test_glued_latin_word_reaches_the_subscription_answer(
    client: TestClient,
) -> None:
    payload = chat(client, "bghitnchtrkftanbihat", "fr")
    assert payload["provider"] in ANSWER_PROVIDERS
    assert any(
        document_id.startswith("portal-docs-darija")
        for document_id in source_ids(payload)
    )
    assert "abonnement" in payload["message"] or "tanbihat" in payload["message"]


def test_glued_arabic_unsubscribe_is_not_a_cancellation_claim(
    client: TestClient,
) -> None:
    payload = chat(client, "بغيتنحبس التنبيهات", "darija")
    assert payload["provider"] in ANSWER_PROVIDERS
    assert "التنبيهات" in payload["message"]
    # The subscription is removed through the API only: the assistant must not
    # pretend it just cancelled anything.
    assert "تم إلغاء اشتراكك" not in payload["message"]
    assert "تم حذف اشتراكك" not in payload["message"]


def test_glued_notifications_word_is_understood(client: TestClient) -> None:
    payload = chat(client, "bghitn7beslesnotif", "fr")
    assert payload["provider"] in ANSWER_PROVIDERS
    assert payload["sources"]


# --- Correction of a previous message ----------------------------------------

def test_corrected_question_answers_with_preceding_history_only(
    client: TestClient,
) -> None:
    # The first turn is replaced by the citizen: only an empty history precedes
    # the corrected message, so the answer must stand on its own.
    payload = chat(
        client,
        "kifach ntchtrk f tanbihat",
        "fr",
        history=[],
    )
    assert payload["provider"] in ANSWER_PROVIDERS
    assert any(
        document_id.startswith("portal-docs-darija")
        for document_id in source_ids(payload)
    )
    assert any(
        marker in payload["message"]
        for marker in ("اشتراك", "abonnement", "الاشتراك")
    )


# --- Language mixing and negation --------------------------------------------

def test_mixed_script_message_keeps_darija(client: TestClient) -> None:
    # Mostly Latin letters with one Arabic word: the answer stays in Darija, in
    # the Latin script the citizen used.
    payload = chat(client, "bghit l'alerte dyal mdinti ولكن بلا SMS", "fr")
    assert payload["provider"] in ANSWER_PROVIDERS
    assert not ARABIC_RE.search(payload["message"])
    assert looks_like_darija_latin(payload["message"])
    assert "SMS" in payload["message"]


def test_short_latin_followup_keeps_the_latin_script(client: TestClient) -> None:
    # "iye" carries no darija marker of its own: the script comes from the
    # previous user turn, not from the portal's Arabic-letter translation.
    payload = chat(
        client,
        "iye",
        "fr",
        history=[
            {"role": "user", "text": "brit n3raf tanbihat"},
            {
                "role": "assistant",
                "text": "واش بغيت تشوف التنبيهات ديال إقليمك ولا تشترك باش توصلك؟",
            },
        ],
        pending="alerts_choice",
    )
    assert payload["provider"] in ANSWER_PROVIDERS
    assert not ARABIC_RE.search(payload["message"])
    assert looks_like_darija_latin(payload["message"])


def test_denied_unsubscribe_does_not_confirm_cancellation(
    client: TestClient,
) -> None:
    payload = chat(
        client,
        "ma bghitch nلغيه",
        "fr",
        history=[
            {"role": "user", "text": "Comment se désabonner des alertes ?"},
            {
                "role": "assistant",
                "text": "Un abonnement peut être supprimé par l'interface de programmation.",
            },
        ],
    )
    assert payload["provider"] in ANSWER_PROVIDERS
    assert "votre abonnement a été supprimé" not in payload["message"].casefold()


# --- Guards that must not swallow a real question ----------------------------

def test_language_count_is_not_blocked_as_medical(client: TestClient) -> None:
    payload = chat(client, "ch7al mn logha kayna f l portail ?", "fr")
    assert payload["provider"] != "safety-guard"
    assert payload["sources"]


def test_limits_question_is_answered_from_the_limits_document(
    client: TestClient,
) -> None:
    payload = chat(client, "Que ne fais-tu jamais ?", "fr")
    assert payload["provider"] in ANSWER_PROVIDERS
    assert "portal-07-limites" in source_ids(payload)
    assert "diagnostic" in payload["message"].casefold()
    assert ">:" not in payload["message"]


def test_out_of_scope_darija_question_is_refused(client: TestClient) -> None:
    payload = chat(client, "3lach l b7ar male7 ?", "darija")
    assert payload["provider"] == "rag-refusal"


# --- Corpus boundaries --------------------------------------------------------

def test_incomplete_contacts_document_is_not_indexed(client: TestClient) -> None:
    response = client.get("/api/v1/citizen/assistant/sources")
    assert response.status_code == 200
    documents = {document["document_id"]: document for document in response.json()}
    assert not any(document_id.startswith("portal-08") for document_id in documents)
    assert {
        "portal-01-presentation",
        "portal-02-langue",
        "portal-03-alertes",
        "portal-04-pharmacies",
        "portal-05-abonnements",
        "portal-06-donnees",
        "portal-07-limites",
    } <= set(documents)


def test_internal_design_notes_never_reach_the_citizen(client: TestClient) -> None:
    # H01 used to quote the engineering notes verbatim ("Les documents de
    # conception…", "Aucune source : « Je ne trouve pas… »"). They describe how
    # the assistant is built, not what the portal offers, so the note document
    # stays out of the index and the remaining sheets carry no bot instruction.
    documents = {
        document["document_id"]
        for document in client.get("/api/v1/citizen/assistant/sources").json()
    }
    assert "chatbot-scope" not in documents

    payload = chat(client, "Quelles fonctionnalités propose le portail ?", "fr")
    assert payload["provider"] in ANSWER_PROVIDERS
    assert "chatbot-scope" not in source_ids(payload)
    answer = payload["message"].casefold()
    for leaked in ("documents de conception", "ne doivent pas être présentés", "aucune source"):
        assert leaked not in answer

    planned = chat(
        client, "Quelles fonctionnalités sont prévues mais pas encore disponibles ?", "fr"
    )["message"].casefold()
    assert "il doit dire" not in planned
    assert "le chatbot doit" not in planned
