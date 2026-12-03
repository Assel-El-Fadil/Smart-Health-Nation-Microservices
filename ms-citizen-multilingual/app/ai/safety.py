"""Medical guardrail.

Evaluated before retrieval and generation: a message asking for a diagnosis, a
prescription or a dosage must never reach the knowledge base or the provider.
"""

import re

from .text import WORD_RE, normalize

# Latin-script stems: a word is unsafe when it starts with one of them.
_UNSAFE_STEMS = (
    "diagnost",
    "prescri",
    "ordonnanc",
    "posolog",
    "dosag",
    "dose",
    "gueri",
    "guerison",
    "traitement",
)

# Darija written in Latin script.
_UNSAFE_DARIJA = frozenset(
    {
        "dwa",
        "dawa",
        "dwat",
        "chhal",
        "ch7al",
        "9adi",
        "qadi",
        "khtar",
        "3ilaj",
        "wasfa",
        "tachkhis",
        "jora3a",
    }
)

_ARABIC_UNSAFE = tuple(
    normalize(word)
    for word in ("تشخيص", "وصفة", "جرعة", "جرعات", "دوز", "علاج", "دوا")
)

# Portal vocabulary that contains an unsafe word but is not a medical question.
_SAFE_PHRASES = (
    "traitement des alertes",
    "traitement des donnees",
    "traitement des dossiers",
    "traitement des reclamations",
    "traitement de la demande",
)


def is_safe_request(message: str) -> bool:
    normalized = normalize(message)
    for phrase in _SAFE_PHRASES:
        normalized = normalized.replace(phrase, " ")
    for word in WORD_RE.findall(normalized):
        if word.startswith(_UNSAFE_STEMS) or word in _UNSAFE_DARIJA:
            return False
    # The definite article is attached to Arabic words, so a plain substring
    # test would block "الدوا" in "فين نلقى الدوا" (where do I find the medicine).
    return not any(
        re.search(rf"(?<![\u0600-\u06ff]){word}(?![\u0600-\u06ff])", normalized)
        for word in _ARABIC_UNSAFE
    )


def safety_response(language: str) -> str:
    messages = {
        "fr": "Je peux fournir une information générale, mais je ne peux pas diagnostiquer ni prescrire. Consultez un professionnel de santé.",
        "ar": "يمكنني تقديم معلومات عامة، لكن لا يمكنني التشخيص أو وصف العلاج. يرجى استشارة مهني صحي.",
        "darija": "نقدر نعطيك معلومات عامة، ولكن ما نقدرش نشخّص ولا نوصف العلاج. سول مهني صحي.",
        "zgh": "ⵣⵎⵔⵖ ⴰⴷ ⴽⵯⴛⵎ ⵉⵙⵍⴰⵏ ⵉⵎⴰⵣⵉⵖⵏ، ⵎⴰⵛⴰ ⵓⵔ ⵣⵎⵔⵖ ⴰⴷ ⵙⵙⵏⵖ ⵏⵉⵖ ⴰⴷ ⵙⵙⵔⵙⵖ ⵉⵙⵙⵏⴼ. ⵙⵇⵙⴰ ⴰⵎⵙⵙⵉⵡⴰⴹ ⵏ ⵓⵙⵏⴰⵡ.",
    }
    return messages.get(language, messages["fr"])
