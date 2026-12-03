import re
from dataclasses import dataclass, field

from ..config import Settings
from .embedder import Embedder
from .groq import GroqProvider
from .rag import DocumentInfo, KnowledgeStore
from .safety import is_safe_request, safety_response

_REFUSALS = {
    "fr": (
        "Je ne trouve pas cette fonctionnalité dans la version actuelle du portail. "
        "Je peux vous aider sur les alertes publiques, les pharmacies, les médicaments "
        "et les abonnements."
    ),
    "ar": (
        "لا أجد هذه الوظيفة في النسخة الحالية من البوابة. يمكنني مساعدتك بخصوص "
        "التنبيهات العامة والصيدليات والأدوية والاشتراكات."
    ),
    "darija": (
        "ما لقيتش هاد الخاصية فهاد النسخة ديال البوابة. نقدر نعاونك على التنبيهات "
        "العامة، الصيدليات، الأدوية والاشتراكات."
    ),
    "zgh": (
        "ⵓⵔ ⵓⴼⵉⵖ ⵜⴰⵡⵓⵔⵉ ⴰⴷ ⴳ ⵜⵍⵇⵇⵉⵎⵜ ⴰⴷ ⵏ ⵓⵙⵏⵓⴱⴳ. ⵣⵎⵔⵖ ⴰⴷ ⴽⵯⴰⵡⵙⵖ ⵖⴼ "
        "ⵉⵙⵍⴰⵏ ⵉⵎⴰⵜⴰⵢⵏ, ⵜⵉⵙⵎⵖⵓⵔⵉⵏ, ⵜⵉⵎⵓⵙⵙⵏⵉⵏ ⴷ ⵉⵙⵎⵓⵜⵜⴳⵏ."
    ),
}

_EXTRACTIVE_PREFIX = {
    "fr": "D'après les sources publiques :",
    "ar": "استنادا إلى المصادر العمومية:",
    "darija": "حسب المصادر العمومية:",
    "zgh": "ⵙⴳ ⵉⵙⵍⴰⵏ ⵉⵎⴰⵜⴰⵢⵏ:",
}


@dataclass(frozen=True)
class AnswerSource:
    document_id: str
    title: str
    chunk_index: int


@dataclass(frozen=True)
class AssistantReply:
    message: str
    provider: str
    grounded: bool
    safety_notice: bool = False
    sources: tuple[AnswerSource, ...] = field(default=())


class LocalFallbackProvider:
    """Extractive provider used when Groq is absent or unavailable."""

    name = "local-fallback"

    def generate(self, question: str, passages: list[str], language: str) -> str:
        prefix = _EXTRACTIVE_PREFIX.get(language, _EXTRACTIVE_PREFIX["fr"])
        selected = _relevant_sentences(question, passages)
        if not selected:
            selected = [_clean_passage(passages[0])[:600]]
        body = (
            "\n".join(f"- {sentence}" for sentence in selected)
            if len(selected) > 1
            else selected[0]
        )
        return f"{prefix}\n{body}"


_WORD_RE = re.compile(r"[a-z0-9\u00e0-\u00ff\u0600-\u06ff\u2d30-\u2d7f]+", re.IGNORECASE)
_SENTENCE_RE = re.compile(r"\n+|(?<=[.!?])\s+")
_STOPWORDS = frozenset(
    "le la les de des du un une et en a au aux pour par avec sans sur dans que qui "
    "quoi comment ou est sont ce cette ces mon ma mes votre vos nos notre je tu il "
    "elle on nous vous ils elles plus pas ne se sa son ses the of to and is are".split()
)


def _words(text: str) -> list[str]:
    return [
        word
        for word in _WORD_RE.findall(text.casefold())
        if len(word) > 2 and word not in _STOPWORDS
    ]


def _stem(word: str) -> str:
    return word[:5] if len(word) >= 5 else word


def _clean_passage(passage: str) -> str:
    text = re.sub(r"^#+\s*", "", passage, flags=re.MULTILINE)
    return re.sub(r"\n{3,}", "\n\n", text).strip()


def _relevant_sentences(question: str, passages: list[str], limit: int = 3) -> list[str]:
    query = {_stem(word) for word in _words(question)}
    if not query:
        return []
    scored: list[tuple[float, str]] = []
    seen: set[str] = set()
    for passage in passages[:4]:
        for raw in _SENTENCE_RE.split(_clean_passage(passage)):
            sentence = raw.strip(" \t-•*")
            if len(sentence) < 20:
                continue
            key = sentence.casefold()
            if key in seen:
                continue
            seen.add(key)
            words = {_stem(word) for word in _words(sentence)}
            if not words:
                continue
            overlap = len(query & words)
            if overlap == 0:
                continue
            score = overlap / len(words) ** 0.5
            if sentence.endswith("?"):
                score *= 0.5
            scored.append((score, sentence))
    scored.sort(key=lambda item: item[0], reverse=True)
    return [sentence for _, sentence in scored[:limit]]


class CitizenAssistant:
    """Safety gate -> retrieval -> grounded generation -> cited sources."""

    def __init__(self, settings: Settings, embedder: Embedder, knowledge: KnowledgeStore) -> None:
        self._settings = settings
        self._embedder = embedder
        self._knowledge = knowledge
        self._fallback = LocalFallbackProvider()
        if settings.ai_provider == "groq" and settings.groq_api_key:
            self._provider = GroqProvider(
                api_key=settings.groq_api_key,
                model=settings.groq_model,
                timeout_seconds=settings.groq_timeout_seconds,
            )
        else:
            self._provider = self._fallback

    @property
    def documents(self) -> list[DocumentInfo]:
        return self._knowledge.documents()

    def answer(self, message: str, language: str) -> AssistantReply:
        if not is_safe_request(message):
            return AssistantReply(
                message=safety_response(language),
                provider="safety-guard",
                grounded=True,
                safety_notice=True,
            )

        query_embedding = self._embedder.embed(message)
        hits = self._knowledge.search(
            query_embedding,
            k=self._settings.rag_top_k,
            min_score=self._settings.rag_min_score,
        )
        if not hits:
            return AssistantReply(
                message=_REFUSALS.get(language, _REFUSALS["fr"]),
                provider="rag-refusal",
                grounded=True,
            )

        passages = [hit.content for hit in hits]
        provider = self._provider
        try:
            text = provider.generate(message, passages, language)
        except Exception:
            text = self._fallback.generate(message, passages, language)
            provider = self._fallback

        sources: list[AnswerSource] = []
        seen: set[tuple[str, int]] = set()
        for hit in hits:
            key = (hit.document_id, hit.chunk_index)
            if key in seen:
                continue
            seen.add(key)
            sources.append(
                AnswerSource(
                    document_id=hit.document_id,
                    title=hit.title,
                    chunk_index=hit.chunk_index,
                )
            )

        return AssistantReply(
            message=text,
            provider=provider.name,
            grounded=True,
            sources=tuple(sources),
        )
