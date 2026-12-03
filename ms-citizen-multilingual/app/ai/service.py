import re
from dataclasses import dataclass, field

from ..config import Settings
from .embedder import Embedder
from .groq import GroqProvider
from .privacy import redact
from .rag import DocumentInfo, KnowledgeStore
from .safety import is_safe_request, safety_response
from .text import WORD_RE, normalize

_REFUSALS = {
    "fr": (
        "Je ne trouve pas cette fonctionnalité dans la version actuelle du portail. "
        "Je peux vous expliquer comment fonctionne le portail, quelles langues il "
        "propose et comment vous abonner aux alertes."
    ),
    "ar": (
        "لا أجد هذه الوظيفة في النسخة الحالية من البوابة. يمكنني شرح كيفية عمل "
        "البوابة، اللغات المتاحة، وكيفية الاشتراك في التنبيهات."
    ),
    "darija": (
        "ما لقيتش هاد الخاصية فهاد النسخة ديال البوابة. نقدر نشرح ليك كيفاش خدامة "
        "البوابة، اللغات اللي فيها، وكيفاش تشترك فالتنبيهات."
    ),
    "zgh": (
        "ⵓⵔ ⵓⴼⵉⵖ ⵜⴰⵡⵓⵔⵉ ⴰⴷ ⴳ ⵜⵍⵇⵇⵉⵎⵜ ⴰⴷ ⵏ ⵓⵙⵏⵓⴱⴳ. ⵣⵎⵔⵖ ⴰⴷ ⴽⵯⴰⵡⵙⵖ ⵖⴼ "
        "ⵓⵙⵏⵓⴱⴳ ⴷ ⵉⵙⵎⵓⵜⵜⴳⵏ."
    ),
}

_EXTRACTIVE_PREFIX = {
    "fr": "D'après les sources publiques :",
    "ar": "استنادا إلى المصادر العمومية:",
    "darija": "حسب المصادر العمومية:",
    "zgh": "ⵙⴳ ⵉⵙⵍⴰⵏ ⵉⵎⴰⵜⴰⵢⵏ:",
}

_CLARIFY = {
    "fr": (
        "Je n'ai pas compris votre question. Pouvez-vous la reformuler en une phrase "
        "simple ? Par exemple : « quelles langues propose le portail ? » ou « comment "
        "s'abonner aux alertes ? »."
    ),
    "ar": (
        "لم أفهم سؤالك. هل يمكنك إعادة صياغته بجملة بسيطة؟ مثلا: «ما اللغات المتاحة "
        "في البوابة؟» أو «كيف أشترك في التنبيهات؟»."
    ),
    "darija": (
        "ما فهمتش سؤالك. واش تقدر تعاودو بصياغة بسيطة؟ مثلا: «شنو اللغات اللي "
        "فالبوابة؟» ولا «كيفاش نشترك فالتنبيهات؟»."
    ),
    "zgh": (
        "ⵓⵔ ⴼⵀⵎⵖ ⵙⵇⵙⴰ ⵏⵏⴽ. ⵜⵣⵎⵔⵜ ⴰⴷ ⵜⵙⵎⵓⵏⵏⵜ ⵜⴰⵍⵖⴰ ⵜⴰⵙⵓⵍⴰⵏⵜ? ⴰⵎⴷⵢⴰ: "
        "«ⵎⴰⵎⴽ ⴰⴷ ⵙⵙⵓⵜⵜⴳⵖ ⵉⵙⵍⴰⵏ»."
    ),
}

_GREETING_TOKENS = frozenset(
    """
    bonjour bonsoir salut hello hi hey hy howdy coucou cc salam salem salamo
    alaykom alaikum ahlan ahlen marhaba marhaban mrhba azul ⴰⵣⵓⵍ fellawen sbah
    lkhir labas labes ca va comment vas tu allez vous how are you
    """.split()
)
_THANKS_TOKENS = frozenset(
    "merci chokran choukran shukran saha thanks thank you thx tanemmirt".split()
)
_GREETING_PHRASES = (
    "السلام عليكم", "سلام", "مرحبا", "أهلا", "اهلا", "صباح الخير", "مساء الخير", "لاباس",
)
_CAPABILITY_HINTS = (
    "que peux tu faire", "qu est ce que tu peux faire", "que sais tu faire",
    "tu peux faire quoi", "tu sers a quoi", "qui es tu", "what can you do",
    "aide moi", "aidez moi", "j ai besoin d aide",
    "ماذا يمكنك", "شنو تقدر", "كيفاش تقدر", "من انت",
)

_SMALL_TALK = {
    "fr": {
        "greeting": (
            "Bonjour ! Je suis l'assistant du portail Smart Health Nation. Je peux vous "
            "expliquer comment fonctionne le portail, quelles langues il propose et "
            "comment vous abonner aux alertes. Comment puis-je vous aider ?"
        ),
        "thanks": (
            "Avec plaisir ! Si vous avez une autre question sur le portail, les langues "
            "ou les abonnements, je suis là."
        ),
        "capabilities": (
            "Je peux expliquer comment consulter les alertes, comment s'abonner, quelles "
            "langues propose le portail et comment accéder à son espace. La recherche de "
            "pharmacies et de médicaments est prévue, mais elle n'est pas encore "
            "disponible. Je ne donne ni diagnostic ni prescription."
        ),
    },
    "ar": {
        "greeting": (
            "مرحبا! أنا مساعد بوابة Smart Health Nation. يمكنني شرح كيفية عمل البوابة، "
            "اللغات المتاحة، وكيفية الاشتراك في التنبيهات. كيف يمكنني مساعدتك؟"
        ),
        "thanks": (
            "على الرحب والسعة! إذا كان لديك سؤال آخر حول البوابة أو اللغات أو "
            "الاشتراكات، فأنا هنا."
        ),
        "capabilities": (
            "يمكنني شرح كيفية الاطلاع على التنبيهات، كيفية الاشتراك، اللغات المتاحة في "
            "البوابة، وكيفية الوصول إلى فضائك. البحث عن الصيدليات والأدوية متوقع لكنه "
            "غير متاح حاليا. لا أقدم تشخيصا ولا وصفة طبية."
        ),
    },
    "darija": {
        "greeting": (
            "سلام! أنا المساعد ديال بوابة Smart Health Nation. نقدر نشرح ليك كيفاش "
            "خدامة البوابة، اللغات اللي فيها، وكيفاش تشترك فالتنبيهات. كيفاش نعاونك؟"
        ),
        "thanks": (
            "بلا جميل! إلا عندك سؤال آخر على البوابة، اللغات ولا الاشتراكات، أنا هنا."
        ),
        "capabilities": (
            "نقدر نشرح ليك كيفاش تشوف التنبيهات، كيفاش تشترك، اللغات اللي فالبوابة، "
            "وكيفاش توصل لفضائك. البحث على الصيدليات والأدوية متوقع ولكن مازال ما "
            "خدامش. ما كنعطيش تشخيص ولا وصفة."
        ),
    },
    "zgh": {
        "greeting": (
            "ⴰⵣⵓⵍ! ⵏⴽⴽⵉ ⴰⵎⵙⵙⵏ ⵏ ⵓⵙⵏⵓⴱⴳ Smart Health Nation. ⵣⵎⵔⵖ ⴰⴷ ⴽⵯⴰⵡⵙⵖ ⵖⴼ "
            "ⵓⵙⵏⵓⴱⴳ ⴷ ⵉⵙⵎⵓⵜⵜⴳⵏ. ⵎⴰⵎⴽ ⵣⵎⵔⵖ ⴰⴷ ⴽⵯⴰⵡⵙⵖ?"
        ),
        "thanks": (
            "ⵜⴰⵏⵎⵎⵉⵔⵜ! ⵎⴽ ⵜⵍⵍⴰ ⵜⵎⵙⵙⵉⵔⵜ ⵢⴰⴹⵏⵉⵏ، ⵏⴽⴽⵉ ⴷⴰ ⵖⵓⵔⴽ."
        ),
        "capabilities": (
            "ⵣⵎⵔⵖ ⴰⴷ ⴽⵯⴰⵡⵙⵖ ⵖⴼ ⵓⵙⵏⵓⴱⴳ ⴷ ⵉⵙⵎⵓⵜⵜⴳⵏ. ⵓⵔ ⵜⵜⴰⴽⵖ ⵜⴰⵙⵙⵉⵏⵜ "
            "ⵏⵖ ⵜⴰⵡⵓⵔⵉ ⵏ ⵓⵎⵙⵙⴰⵏ."
        ),
    },
}


def _small_talk_intent(message: str) -> str | None:
    normalized = normalize(message)
    if not normalized:
        return None
    padded = f" {normalized} "
    if any(phrase in normalized for phrase in _GREETING_PHRASES):
        return "greeting"
    tokens = set(normalized.split())
    if len(tokens) <= 6 and tokens <= _GREETING_TOKENS:
        return "greeting"
    if tokens <= _THANKS_TOKENS:
        return "thanks"
    if any(hint in padded for hint in _CAPABILITY_HINTS):
        return "capabilities"
    return None


_ARABIC_RE = re.compile(r"[\u0600-\u06ff]")
_TIFINAGH_RE = re.compile(r"[\u2d30-\u2d7f]")
_SUPPORTED_LANGUAGES = frozenset({"fr", "ar", "darija", "zgh"})


def _detect_language(message: str, fallback: str) -> str:
    if _ARABIC_RE.search(message):
        return "darija" if fallback == "darija" else "ar"
    if _TIFINAGH_RE.search(message):
        return "zgh"
    return fallback if fallback in _SUPPORTED_LANGUAGES else "fr"


_ASCII_TOKEN_RE = re.compile(r"^[a-z]+$")
_VOWELS = frozenset("aeiouy")


def _looks_unintelligible(message: str) -> bool:
    normalized = normalize(message)
    if not normalized:
        return True
    tokens = normalized.split()
    if all(len(token) <= 2 for token in tokens):
        return True
    if len(tokens) == 1 and _ASCII_TOKEN_RE.match(tokens[0]) and not (_VOWELS & set(tokens[0])):
        return True
    return False


def _search_query(message: str, history: list[tuple[str, str]]) -> str:
    previous = next((text for role, text in reversed(history) if role == "user"), "")
    return f"{previous}\n{message}" if previous else message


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

    def generate(
        self,
        question: str,
        passages: list[str],
        language: str,
        history: list[tuple[str, str]] | None = None,
    ) -> str:
        prefix = _EXTRACTIVE_PREFIX.get(language, _EXTRACTIVE_PREFIX["fr"])
        selected = _relevant_sentences(_search_query(question, history or []), passages)
        if not selected:
            selected = [_clean_passage(passages[0])[:600]]
        body = (
            "\n".join(f"- {sentence}" for sentence in selected)
            if len(selected) > 1
            else selected[0]
        )
        return f"{prefix}\n{body}"


_SENTENCE_RE = re.compile(r"\n+|(?<=[.!?])\s+")
_STOPWORDS = frozenset(
    "le la les de des du un une et en a au aux pour par avec sans sur dans que qui "
    "quoi comment ou est sont ce cette ces mon ma mes votre vos nos notre je tu il "
    "elle on nous vous ils elles plus pas ne se sa son ses the of to and is are".split()
)


def _words(text: str) -> list[str]:
    return [
        word
        for word in WORD_RE.findall(normalize(text))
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

    def answer(
        self,
        message: str,
        language: str,
        history: list[tuple[str, str]] | None = None,
    ) -> AssistantReply:
        history = history or []
        language = _detect_language(message, language)
        if not is_safe_request(message):
            return AssistantReply(
                message=safety_response(language),
                provider="safety-guard",
                grounded=True,
                safety_notice=True,
            )

        intent = _small_talk_intent(message)
        if intent is not None:
            copy = _SMALL_TALK.get(language, _SMALL_TALK["fr"])
            return AssistantReply(message=copy[intent], provider="small-talk", grounded=True)

        # From here on the message reaches retrieval and the provider: redact first.
        message = redact(message)
        history = [(role, redact(text)) for role, text in history]

        query_embedding = self._embedder.embed(_search_query(message, history))
        hits = self._knowledge.search(
            query_embedding,
            k=self._settings.rag_top_k,
            min_score=self._settings.rag_min_score,
        )
        if not hits:
            if _looks_unintelligible(message):
                return AssistantReply(
                    message=_CLARIFY.get(language, _CLARIFY["fr"]),
                    provider="clarify",
                    grounded=True,
                )
            return AssistantReply(
                message=_REFUSALS.get(language, _REFUSALS["fr"]),
                provider="rag-refusal",
                grounded=True,
            )

        passages = [hit.content for hit in hits]
        provider = self._provider
        try:
            text = provider.generate(message, passages, language, history)
        except Exception:
            text = self._fallback.generate(message, passages, language, history)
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
