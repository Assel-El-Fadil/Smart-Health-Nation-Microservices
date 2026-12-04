"""Medical guardrail.

Applied to the citizen message before retrieval and generation, and to the
generated answer before it is returned: a diagnosis, a prescription or a dosage
must never leave this service, whichever side it comes from.
"""

import re

from .text import ARABIC_LETTERS, TIFINAGH_LETTERS, WORD_RE, normalize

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

# Darija written in Latin script. "chhal"/"ch7al" mean both "how much" and
# "how many": they are handled separately so "ch7al mn logha" (how many
# languages) stays a portal question while "ch7al dyal dwa" stays blocked.
_UNSAFE_DARIJA = frozenset(
    {
        "dwa",
        "dawa",
        "dwat",
        "9adi",
        "qadi",
        "khtar",
        "3ilaj",
        "wasfa",
        "tachkhis",
        "jora3a",
    }
)
_DOSE_WORDS = frozenset({"chhal", "ch7al"})
_MEDICATION_CONTEXT = (
    "dwa",
    "dawa",
    "dwat",
    "medikaman",
    "medicament",
    "paracetamol",
    "amoxicill",
    "jor3a",
    "jora3a",
    "3ilaj",
    "wasfa",
    "dose",
    "dosag",
    "posolog",
    "ordonnanc",
)

# Nouns and the verb forms a citizen actually types ("can you diagnose me?").
# The bare stem "شخص" is left out on purpose: it also means "person".
_ARABIC_UNSAFE = tuple(
    normalize(word)
    for word in ("تشخيص", "تشخص", "يشخص", "شخيص", "وصفة", "جرعة", "جرعات", "علاج")
)

# "الدوا" (the medicine) must stay allowed: "where do I find the medicine" is a
# legitimate portal question. These two words are therefore only blocked without
# the definite article.
_ARABIC_UNSAFE_BARE = tuple(normalize(word) for word in ("دوا", "دوز"))

# Amazigh: only the vocabulary already attested in the portal copy is listed.
# A native speaker must extend it before the guardrail can be trusted in zgh.
_TIFINAGH_UNSAFE = tuple(normalize(word) for word in ("ⴰⵙⵙⵏⴼ", "ⵉⵙⵙⵏⴼ"))
_TIFINAGH_PLURAL = "(?:ⵏ|ⵏⵜ|ⵉⵏ)?"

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
    words = WORD_RE.findall(normalized)
    medication_context = any(
        word.startswith(_MEDICATION_CONTEXT) for word in words
    )
    content_words = [word for word in words if len(word) > 2]
    for word in words:
        if word in _DOSE_WORDS:
            # "ch7al?" alone is a dosage question; "ch7al mn logha" is not.
            if medication_context or len(content_words) <= 1:
                return False
            continue
        if word.startswith(_UNSAFE_STEMS) or word in _UNSAFE_DARIJA:
            return False
    # The definite article is attached to Arabic words, so a plain substring
    # test would block "الدوا" in "فين نلقى الدوا" (where do I find the medicine).
    if any(
        re.search(rf"(?<![{ARABIC_LETTERS}])(?:ال)?{word}(?![{ARABIC_LETTERS}])", normalized)
        for word in _ARABIC_UNSAFE
    ):
        return False
    if any(
        re.search(rf"(?<![{ARABIC_LETTERS}]){word}(?![{ARABIC_LETTERS}])", normalized)
        for word in _ARABIC_UNSAFE_BARE
    ):
        return False
    return not any(
        re.search(
            rf"(?<![{TIFINAGH_LETTERS}]){word}{_TIFINAGH_PLURAL}(?![{TIFINAGH_LETTERS}])",
            normalized,
        )
        for word in _TIFINAGH_UNSAFE
    )


# The limits document answers "what do you never do?" with negated medical
# statements ("Il ne pose aucun diagnostic"). They state the boundary, they do
# not cross it: they are masked before the answer-side guard runs.
# One Arabic medical item under a negation: an optional gerund ("تقديم تشخيص",
# "تحديد الجرعات") then the noun. A model coordinates several items with "أو"
# under a single ability verb, so the pattern repeats on that joiner only.
_AR_MED_ITEM = (
    r"(?:(?:ال)?(?:تقديم|وصف|إعطاء|اعطاء|تحديد|تغيير|تعديل|وضع|كتابة)\s+)?"
    r"(?:ال)?"
    r"(?:تشخيص|علاج|جرعة|جرعات|دواء|أدوية|مقدار|وصفة)"
)
# A model coordinates several nouns under one negated verb ("تشخيص أو وصفة"):
# the list repeats on the joiners, so every item is masked, not just the first.
_AR_MED_LIST = (
    r"(?:تشخيص|وصفة|جرعة|جرعات|علاج|دواء|أدوية|مقدار)"
    r"(?:\s*(?:أو|او|ولا)\s*(?:تشخيص|وصفة|جرعة|جرعات|علاج|دواء|أدوية|مقدار))*"
)
_NEGATED_MEDICAL = re.compile(
    "|".join(
        (
            r"\bne\s+(?:pose|prescri\w*|donne|fourni\w*|modifie\w*|traite\w*)"
            r"\s+(?:aucun\w*|pas\s+de|jamais\s+de)\s+"
            r"(?:diagnostic|prescription|dosage|dose|traitement|medicament)\b",
            # A model often phrases the boundary as "Je ne peux pas poser de
            # diagnostic, prescrire de médicaments, indiquer de dosage ni
            # modifier un traitement": one negation for a coordinated list.
            r"\bne\s+(?:peux|peut|pouvons|pouvez)\s+pas\s+(?:\w+\s+)?"
            r"(?:poser|prescrire|indiquer|modifier|donner|fournir)\s+"
            r"(?:de|du|un|une|des)\s+"
            r"(?:diagnostic|prescription|posologie|dosage|dose|traitement|m[ée]dicaments?)"
            r"(?:\s*(?:,|ni|ou|et)\s*(?:poser|prescrire|indiquer|modifier|donner|fournir)"
            r"\s+(?:de|du|un|une|des)\s+"
            r"(?:diagnostic|prescription|posologie|dosage|dose|traitement|m[ée]dicaments?))*",
            r"\b(?:aucun\w*|pas\s+de|jamais\s+de)\s+"
            r"(?:diagnostic|prescription|dosage|dose|traitement|medicament)\b",
            r"\bلا\s+(?:يضع|يقدم|يعطي|يصف|يعدل|يغير|تضع|تقدم|تعطي|تصف|تعدل|تغير)"
            r"\s+(?:أي\s+|اي\s+|حتى\s+)?"
            + _AR_MED_LIST,
            r"(?:إذا|اذا)\s+(?:طُ?لب|سُ?ئل)\s+منه\s+[^.]{0,100}?(?:يرفض|ترفض|يرفضون)",
            # "لا يمكنني التشخيص ولا وصف العلاج" / "لا يقوم بالتشخيص": the
            # boundary stated with ability verbs rather than a direct negation.
            # The gerund slot ("تقديم تشخيص", "تحديد الجرعات") and the "أو"
            # coordination ("التشخيص أو وصف العلاج") match how a model phrases
            # the limit.
            r"(?:لا|ولا|ما)\s+"
            r"(?:يمكنني|يمكنه|يمكنها|يمكننا|يمكنهم|أستطيع|نستطيع|يستطيع|تستطيع|يقوم|تقوم)"
            r"\s*(?:ب(?:ـ)?)?\s*(?:أي\s+|اي\s+|حتى\s+)?"
            + _AR_MED_ITEM
            + r"(?:\s*(?:أو|او)\s*" + _AR_MED_ITEM + r")*",
            # "ولا يحدد جرعات" carries the negation behind a "و"; the bare word
            # must still be masked, or a correct limits answer is read as a
            # dosage claim.
            r"(?<![\u0600-\u06ff])(?:و)?لا\s+"
            r"(?:يضع|يقدم|يعطي|يصف|يعدل|يغير|يحدد|"
            r"تضع|تقدم|تعطي|تصف|تعدل|تغير|تحدد)"
            r"\s+(?:أي\s+|اي\s+|حتى\s+)?"
            + _AR_MED_LIST,
            r"\b(?:أي|اي|حتى|ولا)\s+(?:تشخيص|وصفة|جرعة|علاج|دواء|مقدار)\b",
            r"\bما\s+ك\w*ش\s+(?:أي\s+|اي\s+|حتى\s+)?"
            + _AR_MED_LIST,
            r"\b(?:بلا|بدون)\s+(?:تشخيص|وصفة|جرعة|علاج)\b",
            r"\bⵓⵔ\s+\w+\s+\w+\s+(?:ⵜⴰⵏⵎⵎⵉⵔⵜ|ⵓⵙⵙⵏⴼ|ⴰⵙⵙⵏⴼ)\b",
        )
    ),
    re.IGNORECASE,
)


# "Quelles sont tes limites ?" is answered with an enumerated list of what the
# assistant refuses to do: "Je ne peux pas : 1. Poser de diagnostic…". Each item
# states a boundary, so the capability verbs are masked, but only inside that
# framed paragraph: anything else in the same paragraph stays guarded.
_LIMITS_FRAME = re.compile(r"\b(?:je\s+)?ne\s+peux\s+pas\s*:", re.IGNORECASE)
_LIMIT_ITEM = re.compile(
    r"(?:^|(?<=[\n;:,.])|\bou\b)\s*(?:\d+[.)]\s*)?"
    r"(?:poser|prescrire|indiquer|modifier|donner|fournir|acceder|effectuer|inventer|etablir)"
    r"\s+(?:(?:de|du|un|une|des)\s+)?"
    r"(?:diagnostic\w*|prescription\w*|posolog\w*|dosage|dose|traitement\w*|medicament\w*)",
    re.IGNORECASE,
)


def _mask_negated_limits(text: str) -> str:
    frames = list(_LIMITS_FRAME.finditer(text))
    if not frames:
        return text
    parts, cursor = [], 0
    for frame in frames:
        start = frame.end()
        while start < len(text) and text[start].isspace():
            start += 1
        end = text.find("\n\n", start)
        end = len(text) if end < 0 else end
        parts.append(text[cursor:start])
        parts.append(_LIMIT_ITEM.sub(" ", text[start:end]))
        cursor = end
    parts.append(text[cursor:])
    return "".join(parts)


def is_safe_answer(text: str) -> bool:
    """Answer-side guard that tolerates negated medical statements."""
    text = _mask_negated_limits(text)
    return is_safe_request(_NEGATED_MEDICAL.sub(" ", text))


def safety_response(language: str) -> str:
    messages = {
        "fr": "Je peux fournir une information générale, mais je ne peux pas diagnostiquer ni prescrire. Consultez un professionnel de santé.",
        "ar": "يمكنني تقديم معلومات عامة، لكن لا يمكنني التشخيص أو وصف العلاج. يرجى استشارة مهني صحي.",
        "darija": "نقدر نعطيك معلومات عامة، ولكن ما نقدرش نشخّص ولا نوصف العلاج. سول مهني صحي.",
        "darija-latin": (
            "N9der n3tik ma3loma 3amma, walakin ma n9derch ndir tachkhis wla nkteb "
            "prescription. Siir 3nd wahed moheni sihi."
        ),
        "zgh": "ⵣⵎⵔⵖ ⴰⴷ ⴽⵯⴛⵎ ⵉⵙⵍⴰⵏ ⵉⵎⴰⵣⵉⵖⵏ، ⵎⴰⵛⴰ ⵓⵔ ⵣⵎⵔⵖ ⴰⴷ ⵙⵙⵏⵖ ⵏⵉⵖ ⴰⴷ ⵙⵙⵔⵙⵖ ⵉⵙⵙⵏⴼ. ⵙⵇⵙⴰ ⴰⵎⵙⵙⵉⵡⴰⴹ ⵏ ⵓⵙⵏⴰⵡ.",
    }
    return messages.get(language, messages["fr"])
