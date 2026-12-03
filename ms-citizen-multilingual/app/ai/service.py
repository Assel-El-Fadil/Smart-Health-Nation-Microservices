from dataclasses import dataclass, field
import re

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
        del question
        prefix = _EXTRACTIVE_PREFIX.get(language, _EXTRACTIVE_PREFIX["fr"])
        return f"{prefix}\n{_clean_passage(passages[0])}"


def _clean_passage(passage: str, max_chars: int = 600) -> str:
    text = re.sub(r"^#+\s*", "", passage, flags=re.MULTILINE)
    text = re.sub(r"\n{3,}", "\n\n", text).strip()
    if len(text) <= max_chars:
        return text
    window = text[:max_chars]
    boundary = max(window.rfind(". "), window.rfind("\n"))
    if boundary < max_chars // 2:
        boundary = max_chars
    return f"{window[: boundary + 1].strip()} …"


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
