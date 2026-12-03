"""Shared text normalisation for the assistant pipeline.

The specification requires lowercase, Latin accents removed, Arabic variants
unified, tatweel and short vowels removed, Darija digits kept (3, 7, 9) and
punctuation dropped.
"""

import re
import unicodedata

WORD_RE = re.compile(r"[a-z0-9\u00e0-\u00ff\u0600-\u06ff\u2d30-\u2d7f]+", re.IGNORECASE)

_TATWEEL = "\u0640"
# NFD already turns أ إ آ into ا by dropping the hamza mark; these letters need
# an explicit mapping.
_ARABIC_VARIANTS = str.maketrans({"ة": "ه", "ى": "ي", "ؤ": "و", "ئ": "ي"})


def normalize(text: str) -> str:
    folded = unicodedata.normalize("NFD", text.casefold())
    folded = "".join(ch for ch in folded if unicodedata.category(ch) != "Mn")
    folded = folded.replace(_TATWEEL, "").translate(_ARABIC_VARIANTS)
    return " ".join(WORD_RE.findall(folded))
