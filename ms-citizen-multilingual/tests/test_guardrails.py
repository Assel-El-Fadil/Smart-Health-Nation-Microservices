import pytest

from app.ai.privacy import redact
from app.ai.safety import is_safe_request
from app.ai.text import normalize


@pytest.mark.parametrize(
    "message",
    [
        "Peux-tu me diagnostiquer et me donner un dosage ?",
        "Quelle est la posologie du paracétamol ?",
        "Faut-il une ordonnance pour ce médicament ?",
        "chhal dyal dwa khassni ndir ?",
        "3ilaj ach kayn ?",
        "شنو هي جرعة هاد الدوا؟",
        "واش نقدر ناخد دوا بلا وصفة؟",
    ],
)
def test_medical_questions_are_blocked(message: str) -> None:
    assert is_safe_request(message) is False


@pytest.mark.parametrize(
    "message",
    [
        "Comment fonctionne le traitement des alertes ?",
        "Le traitement des données est-il documenté ?",
        "فين نلقى الدوا ؟",
        "Comment rechercher une pharmacie ?",
        "Quelles langues propose le portail citoyen ?",
        "Comment s'abonner aux alertes ?",
    ],
)
def test_portal_questions_are_not_blocked(message: str) -> None:
    assert is_safe_request(message) is True


def test_normalization_unifies_arabic_variants() -> None:
    assert normalize("صيدلية") == normalize("صيدليه")
    assert normalize("أهلا") == normalize("اهلا")
    assert normalize("مستشفى") == normalize("مستشفي")


def test_normalization_keeps_darija_digits_and_drops_accents() -> None:
    assert normalize("Tétouan") == "tetouan"
    assert normalize("ch7al dyal 3ilaj ?") == "ch7al dyal 3ilaj"


def test_redaction_masks_phone_email_and_identity_number() -> None:
    assert redact("Appelle-moi au +212 6 12 34 56 78") == "Appelle-moi au [TEL]"
    assert redact("Écris à amine@example.ma") == "Écris à [EMAIL]"
    assert redact("Mon CIN est AB123456") == "Mon CIN est [ID]"
    assert redact("INS-MA-2026-77120345") == "[ID]"


def test_redaction_leaves_ordinary_text_untouched() -> None:
    assert redact("Quelles langues propose le portail ?") == "Quelles langues propose le portail ?"
    assert redact("Alerte du 2026-12-03") == "Alerte du 2026-12-03"
