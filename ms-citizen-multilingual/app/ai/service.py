import logging
import math
import re
from dataclasses import dataclass, field

from ..config import Settings
from .embedder import Embedder
from .groq import GroqProvider
from .privacy import redact
from .rag import DocumentInfo, KnowledgeStore, RetrievedChunk
from .safety import is_safe_answer, is_safe_request, safety_response
from .text import WORD_RE, normalize
from .understanding import (
    Analysis,
    analyze,
    canonical_terms,
    has_lexical_support,
    looks_like_darija_latin,
    requested_language,
    segment_message,
)

logger = logging.getLogger(__name__)

# Topic stems of the indexed corpus, used to tell a real (if poorly worded)
# question from an off-topic one that shares a single lucky word. Prefixes are
# compared against tokens already truncated to five characters.
_DOMAIN_STEMS = (
    "porta",
    "بوابه",
    "pharm",
    "صيدل",
    "alert",
    "تنبي",
    "lang",
    "لغه",
    "لغات",
    "logha",
    "lough",
    "conve",
    "محاد",
    "messa",
    "donne",
    "بيانا",
    "diag",
    "تشخ",
    "limit",
    "حدود",
    "abonn",
    "اشتر",
    "sms",
    "emai",
    "بريد",
    "push",
    "web",
    "sante",
    "smart",
    "health",
    "nation",
    "horaire",
    "garde",
    "ville",
    "mdina",
    "urgence",
    "طوار",
)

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
    "darija-latin": (
        "Ma l9itch had l khassiya f had l version dyal l portail. N9der nchra7 lik "
        "kifach kaykhdem l portail, chno homa les langues li fih, w kifach tchtrek "
        "f les tanbihat."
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
    "darija-latin": "3la 7sab les sources publiques :",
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
    "darija-latin": (
        "Ma fhemtch so2alek. Wach t9der t3awdo b jomla sahla? Matalan: «chnowa "
        "les langues li f l portail?» wla «kifach nchtrek f les tanbihat?»."
    ),
    "zgh": (
        "ⵓⵔ ⴼⵀⵎⵖ ⵙⵇⵙⴰ ⵏⵏⴽ. ⵜⵣⵎⵔⵜ ⴰⴷ ⵜⵙⵎⵓⵏⵏⵜ ⵜⴰⵍⵖⴰ ⵜⴰⵙⵓⵍⴰⵏⵜ? ⴰⵎⴷⵢⴰ: "
        "«ⵎⴰⵎⴽ ⴰⴷ ⵙⵙⵓⵜⵜⴳⵖ ⵉⵙⵍⴰⵏ»."
    ),
}

# One targeted question when "les alertes" can mean "read them" or "subscribe".
_CLARIFY_ALERTS = {
    "fr": (
        "Souhaitez-vous consulter les alertes de votre province, ou vous abonner "
        "pour les recevoir ?"
    ),
    "ar": (
        "هل تريد الاطلاع على تنبيهات إقليمك أم الاشتراك لتلقيها؟"
    ),
    "darija": (
        "واش بغيت تشوف التنبيهات ديال إقليمك ولا تشترك باش توصلك؟"
    ),
    "darija-latin": (
        "Wach bghiti tchof les tanbihat dyal iqlimk, wla tchtrek bach toslek?"
    ),
    "zgh": (
        "ⵉⵙ ⵜⴱⵖⵉⵜ ⴰⴷ ⵜⵙⵙⵏⵜ ⵉⵙⵍⴰⵏ ⵏ ⵓⵎⵏⵣⵡⵉ ⵏⵏⴽ ⵏⵖ ⴰⴷ "
        "ⵜⵙⵙⵓⵜⵜⴳⵜ ⴰⴷ ⵜⵏ ⵜⴰⵡⵉⵜ?"
    ),
}

def _answer_variant(
    language: str, message: str, history: list[tuple[str, str]] | None = None
) -> str:
    """Darija has two scripts; the answer must use the script of the question.

    An arabizi question gets a Latin-letter answer even when the retrieved
    passage is written in Arabic letters: the provider reformulates it.
    """
    if language != "darija":
        return language
    if looks_like_darija_latin(message):
        return "darija-latin"
    if _ARABIC_CHAR_RE.search(message):
        return "darija"
    # A short Latin-script follow-up with no darija marker of its own ("iye")
    # keeps the script of the previous user turn.
    for role, text in reversed(history or []):
        if role == "user":
            return "darija-latin" if looks_like_darija_latin(text) else "darija"
    return "darija"


def _provider_language(copy_language: str) -> str:
    if copy_language == "darija-latin":
        # Groq slipped Arabic suffixes ("kay3tiش") into otherwise Latin answers:
        # ask for Latin letters only, arabizi digits (3, 7, 9) included.
        return "darija en arabizi : uniquement des lettres latines, aucun caractère arabe"
    return copy_language


# Darija is indexed twice, in Arabic letters and in Latin letters. A question
# written in one script must be answered from the passage in the same script,
# so the extractive fallback does not hand a Latin question an Arabic body.
_DARIJA_SCRIPT_DOCUMENT = {
    "darija": "portal-docs-darija-ar",
    "darija-latin": "portal-docs-darija-latin",
}


_GREETING_TOKENS = frozenset(
    """
    bonjour bonsoir salut hello hi hey hy howdy coucou cc salam salem salamo
    alaykom alaikum ahlan ahlen marhaba marhaban mrhba azul ⴰⵣⵓⵍ fellawen
    ⴼⵍⵍⴰⵡⵏ sbah lkhir msa labas labes ca va comment vas tu allez vous how are you
    akhuya akhouya khoya khouya akhi
    """.split()
)
_THANKS_TOKENS = frozenset(
    """
    merci beaucoup bcp chokran choukran shukran saha thanks thank you thx tanemmirt
    bezaf bzaf شكرا شكر جزيلا بزاف ⵜⴰⵏⵎⵎⵉⵔⵜ
    """.split()
)
_GREETING_PHRASES = (
    "السلام عليكم", "سلام", "مرحبا", "أهلا", "اهلا", "صباح الخير", "مساء الخير", "لاباس",
)
_CAPABILITY_HINTS = (
    "que peux tu faire", "qu est ce que tu peux faire", "que sais tu faire",
    "qu est ce que tu sais faire", "tu sais faire quoi",
    "tu peux faire quoi", "tu sers a quoi", "qui es tu", "what can you do",
    "aide moi", "aidez moi", "j ai besoin d aide",
    "ماذا يمكنك", "شنو تقدر", "كيفاش تقدر", "من انت",
    "chno t9der", "chnowa t9der", "ach t9der", "t9der dir", "t9der tdir",
    "ⵜⵣⵎⵔⴷ", "ⴰⴷ ⵜⵙⵙⵏⴷ",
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
    "darija-latin": {
        "greeting": (
            "Salam! Ana l assistant dyal portail Smart Health Nation. N9der nchra7 "
            "lik kifach kaykhdem l portail, chno homa les langues li fih, w kifach "
            "tchtrek f les tanbihat. Kifach n3awnek?"
        ),
        "thanks": (
            "Bla jmil! Ila 3andek so2al akhor 3la l portail, les langues wla les "
            "abonnements, ana hna."
        ),
        "capabilities": (
            "N9der nchra7 lik kifach tchof les tanbihat, kifach tchtrek, les langues "
            "li f l portail, w kifach tos l espace dyalek. L recherche dyal les "
            "pharmacies w les médicaments mazal ma kaynach. Ma kan3tikch tachkhis "
            "wla prescription."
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
    # A follow-up that names its own topic ("et pour les pharmacies ?") must not
    # inherit the previous subject's words: they would pull in passages about
    # that subject and hide the new one.
    if _words(message):
        return message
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
    pending: str | None = None
    action: str | None = None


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
            # No sentence in the retrieved passages answers the question. Dumping
            # one anyway would ground a refusal or an off-topic paragraph; let the
            # caller answer that nothing was found instead.
            return ""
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
    "elle on nous vous ils elles plus pas ne se sa son ses the of to and is are "
    # Latin darija function words: without them "kayna" or "ch7al" matches a
    # generic sentence and pulls it above the one that answers the question.
    "ch7al chhal kayn kayna fin mn dyal bghit brit bghitch n3raf mazal daba ghi "
    "ghir wach chno ach kifach kifash homa 3la had hada hadi "
    # Emphasis adverbs match many unrelated sentences ("uniquement par l'API"):
    # they must not outscore the topic word that the question is about.
    "uniquement seulement plutot vraiment reellement juste surtout".split()
)
# Arabic and Darija function words. Without them, any sentence sharing "ما" or
# "في" with the question scores as relevant and can pull in an unrelated one.
_ARABIC_STOPWORDS = frozenset(
    "ما في من على الى عن مع هذا هذه هاد هو هي هم ان لا لم لن قد ثم او كل بعض غير "
    "حتى ولا لكن و كان كانت يكون كاين كاينة ديال ف ب ل الا شنو اشني كيفاش واش "
    "كيوقع يوقع كي كت شي كيف الذي التي ابدا".split()
)

_ARABIC_PREFIX_RE = re.compile(r"^(?:[وفبلك]?ال|لل)")
_ARABIC_VERB_PREFIX_RE = re.compile(r"[تيناي]")
_ARABIC_CHAR_RE = re.compile(r"[\u0600-\u06ff]")


def _words(text: str) -> list[str]:
    return [
        word
        for word in WORD_RE.findall(normalize(text))
        if len(word) > 2 and word not in _STOPWORDS and word not in _ARABIC_STOPWORDS
    ]


def _stem(word: str) -> str:
    # "الاشتراك" and "اشترك" must share a stem, and so must "فالتنبيهات" and
    # "التنبيهات": strip the Arabic article and its prepositions first. The
    # imperfect prefix ("تشترك", "كيديرش") is then dropped too, otherwise the
    # question's verb never matches the document's conjugated form.
    word = _ARABIC_PREFIX_RE.sub("", word)
    if len(word) >= 6 and _ARABIC_CHAR_RE.match(word):
        word = _ARABIC_VERB_PREFIX_RE.sub("", word, count=1)
    return word[:5] if len(word) >= 5 else word


def _clean_passage(passage: str) -> str:
    text = re.sub(r"^#+\s*", "", passage, flags=re.MULTILINE)
    return re.sub(r"\n{3,}", "\n\n", text).strip()


def _relevant_sentences(question: str, passages: list[str], limit: int = 3) -> list[str]:
    query = {_stem(word) for word in _words(question)}
    if not query:
        return []
    candidates: list[tuple[str, set[str]]] = []
    seen: set[str] = set()
    for passage in passages:
        for raw in _SENTENCE_RE.split(passage):
            stripped = raw.lstrip()
            # A heading is a label, not an answer: after stopword removal it is
            # short, so it would outscore the sentence that actually carries the
            # information. A blockquote carries editorial notes about the
            # document, not a fact for the citizen.
            if stripped.startswith("#") or stripped.startswith(">"):
                continue
            # Table rows are never prose; quoting one shows the citizen a raw
            # "| Endpoint | Statut |" line.
            if "|" in raw:
                continue
            sentence = _clean_passage(raw).strip(" \t-•*")
            # Editorial notes are written as "-> ...": after the bullet strip
            # they start with ">", which the check above could not see.
            if sentence.startswith(">"):
                continue
            # 15 characters keeps a short bullet ("ما كيديرش أي تشخيص.") while
            # dropping list labels and stray fragments.
            if len(sentence) < 15 or sentence.endswith(":"):
                continue
            key = sentence.casefold()
            if key in seen:
                continue
            seen.add(key)
            words = {_stem(word) for word in _words(sentence)}
            if not words:
                continue
            # The final guard checks the whole answer; skipping an unsafe sentence
            # here keeps the rest of the answer instead of losing all of it.
            if not is_safe_answer(sentence):
                continue
            candidates.append((sentence, words))
    if not candidates:
        return []
    # A word shared by most sentences ("portail", "البوابة") is the topic, not
    # the answer: weight each shared stem by inverse sentence frequency so the
    # sentence carrying "conversations" beats a generic presentation sentence.
    document_frequency: dict[str, int] = {}
    for _, words in candidates:
        for stem in query & words:
            document_frequency[stem] = document_frequency.get(stem, 0) + 1
    total = len(candidates)
    scored: list[tuple[float, str]] = []
    for sentence, words in candidates:
        overlap = query & words
        if not overlap:
            continue
        weight = sum(
            math.log((total + 1) / (document_frequency[stem] + 0.5))
            for stem in overlap
        )
        score = weight / len(words) ** 0.5
        if sentence.endswith("?"):
            score *= 0.5
        scored.append((score, sentence))
    if not scored:
        return []
    scored.sort(key=lambda item: item[0], reverse=True)
    floor = scored[0][0] * 0.35
    return [sentence for score, sentence in scored if score >= floor][:limit]


class CitizenAssistant:
    """Safety gate -> interpretation -> retrieval -> grounded answer -> sources."""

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

    def _search_variants(
        self,
        variants: tuple[str, ...],
        tokens: frozenset[str],
        language: str,
        min_score: float | None = None,
        limit: int | None = None,
    ) -> list[RetrievedChunk]:
        floor = self._settings.rag_min_score if min_score is None else min_score
        top = self._settings.rag_top_k if limit is None else limit
        merged: dict[tuple[str, int], RetrievedChunk] = {}
        for variant in variants:
            embedding = self._embedder.embed(variant)
            for hit in self._knowledge.search(
                embedding,
                k=max(top, self._settings.rag_top_k),
                min_score=floor,
                language=language,
            ):
                if not has_lexical_support(f"{hit.title} {hit.content}", set(tokens)):
                    continue
                key = (hit.document_id, hit.chunk_index)
                if key not in merged or hit.score > merged[key].score:
                    merged[key] = hit
        return sorted(merged.values(), key=lambda hit: hit.score, reverse=True)[:top]

    def _lexical_rescue(
        self, analysis: Analysis, language: str
    ) -> list[RetrievedChunk]:
        """Find a passage that shares at least two question words.

        Used only when vector search found nothing quotable: a technical bullet
        far from the question's embedding ("avec repli en mémoire si la base est
        absente") still carries the answer, and two shared rare words are
        specific enough to ground it.
        """
        tokens = set(analysis.tokens)
        if len(tokens) < 2:
            return []
        pool = self._search_variants(
            analysis.variants,
            analysis.tokens,
            language,
            min_score=0.0,
            limit=100,
        )
        scored: list[tuple[int, RetrievedChunk]] = []
        for hit in pool:
            content = normalize(f"{hit.title} {hit.content}")
            matched = sum(
                1
                for token in tokens
                if (token[:5] if len(token) >= 5 else token) in content
            )
            if matched >= 2:
                scored.append((matched, hit))
        if not scored:
            return []
        scored.sort(key=lambda item: (item[0], item[1].score), reverse=True)
        best = scored[0][0]
        return [hit for matched, hit in scored if matched == best][:2]

    def _retrieve(self, analysis: Analysis, language: str) -> list[RetrievedChunk]:
        hits = self._search_variants(analysis.variants, analysis.tokens, language)
        if hits:
            return hits
        # A relevant passage in another approved version is better than a
        # refusal, but only the model can restitute it in the citizen's
        # language: the extractive fallback would answer in the passage's
        # language, which breaks the language rule.
        if self._provider is not self._fallback:
            for other in ("fr", "ar", "darija", "zgh"):
                if other == language:
                    continue
                hits = self._search_variants(analysis.variants, analysis.tokens, other)
                if hits:
                    return hits
        # Darija scores low on the hashing embedder. When the message carries a
        # recognised concept, accept a passage below the usual floor only if the
        # passage itself states that concept: the probe keeps a hash collision
        # from grounding an unrelated chunk.
        probes = [
            term
            for term in normalize(canonical_terms(analysis.concepts, language)).split()
            if len(term) >= 4
        ]
        if probes:
            relaxed = self._search_variants(
                analysis.variants,
                analysis.tokens,
                language,
                min_score=max(0.05, self._settings.rag_min_score / 3),
            )
            matched = [
                hit
                for hit in relaxed
                if any(
                    probe[:5] in normalize(f"{hit.title} {hit.content}")
                    for probe in probes
                )
            ]
            if matched:
                return matched
        return []

    @staticmethod
    def _fallback_question(
        analysis: Analysis, message: str, language: str
    ) -> str:
        expansion = canonical_terms(analysis.concepts | set(analysis.channels), language)
        # analysis.query already carries the previous turn when the message has
        # no topic of its own ("ma bghitch nلغيه" after a question about
        # unsubscribing); a message with its own topic stays alone.
        segmented = segment_message(analysis.query)
        return f"{expansion} {segmented}".strip() if expansion else segmented

    def _both_answer(
        self,
        analysis: Analysis,
        passages: list[str],
        language: str,
        copy_language: str | None = None,
    ) -> str:
        """Answer a bare "yes" to "read or subscribe?" with both, not a guess."""
        copy_language = copy_language or language
        selected: list[str] = []
        for concepts in ({"alerts", "consult"}, {"alerts", "subscribe"}):
            query = canonical_terms(concepts, language)
            for sentence in _relevant_sentences(query, passages, limit=2):
                if sentence not in selected:
                    selected.append(sentence)
        if not selected:
            return ""
        body = (
            "\n".join(f"- {sentence}" for sentence in selected[:4])
            if len(selected) > 1
            else selected[0]
        )
        prefix = _EXTRACTIVE_PREFIX.get(copy_language, _EXTRACTIVE_PREFIX["fr"])
        return f"{prefix}\n{body}"

    def _generate(
        self,
        analysis: Analysis,
        message: str,
        language: str,
        hits: list[RetrievedChunk],
        history: list[tuple[str, str]],
        copy_language: str | None = None,
    ) -> tuple[str, str]:
        copy_language = copy_language or language
        passages = [hit.content for hit in hits]
        if analysis.intent == "alerts_both" and self._provider is self._fallback:
            return (
                self._both_answer(analysis, passages, language, copy_language),
                self._fallback.name,
            )
        provider = self._provider
        if analysis.intent == "alerts_both":
            question = {
                "fr": "Comment consulter les alertes et comment s'abonner pour les recevoir ?",
                "ar": "كيف أطلع على التنبيهات وكيف أشترك لتلقيها؟",
                "darija": "كيفاش نشوف التنبيهات وكيفاش نشترك باش توصلني؟",
                "darija-latin": (
                    "Kifach nchof les tanbihat w kifach nchtrek bach toslni?"
                ),
                "zgh": "ⵎⴰⵎⴽ ⴰⴷ ⵙⵙⵏⵖ ⵉⵙⵍⴰⵏ ⴷ ⵎⴰⵎⴽ ⴰⴷ ⵙⵙⵓⵜⵜⴳⵖ?",
            }.get(copy_language, analysis.query)
        else:
            question = message
        extractive = provider is self._fallback
        if extractive:
            # The extractive provider cannot match a glued word against a
            # passage: give it the segmented question plus the canonical terms
            # that made retrieval succeed. The context is already in
            # analysis.query, so history must not be prepended twice.
            question = self._fallback_question(analysis, message, language)
        try:
            text = provider.generate(
                question,
                passages,
                copy_language if extractive else _provider_language(copy_language),
                None if extractive else history,
            )
        except Exception as exc:
            # A quota error or a network blip must not surface as a raw 500, but
            # it must be visible: without this line a silent local answer looks
            # like a Groq answer in the logs and in the evaluation.
            logger.warning(
                "provider %s failed (%s: %s); answering with local fallback",
                provider.name,
                type(exc).__name__,
                exc,
            )
            provider = self._fallback
            if analysis.intent == "alerts_both":
                text = self._both_answer(analysis, passages, language, copy_language)
            else:
                text = self._fallback.generate(
                    self._fallback_question(analysis, message, language),
                    passages,
                    copy_language,
                    None,
                )
        else:
            if not text.strip() and provider is not self._fallback:
                # A reasoning model can spend the whole token budget before
                # writing: an empty completion is a failed call, not an empty
                # answer, so quote the passages locally instead of refusing.
                logger.warning(
                    "provider %s returned an empty answer; answering with local fallback",
                    provider.name,
                )
                provider = self._fallback
                if analysis.intent == "alerts_both":
                    text = self._both_answer(analysis, passages, language, copy_language)
                else:
                    text = self._fallback.generate(
                        self._fallback_question(analysis, message, language),
                        passages,
                        copy_language,
                        None,
                    )
        return text, provider.name

    @staticmethod
    def _matched_tokens(analysis: Analysis, hits: list[RetrievedChunk]) -> set[str]:
        content = normalize(" ".join(f"{hit.title} {hit.content}" for hit in hits))
        return {
            token
            for token in analysis.tokens
            if (token[:5] if len(token) >= 5 else token) in content
        }

    @staticmethod
    def _grounds_off_topic(matched: set[str]) -> bool:
        """Two shared words, or one that is a domain word, mean it is on-topic.

        An off-topic question can still share a single generic word with a
        passage ("فريق" in a meta note): that is a hash coincidence, not a
        topic. A single shared *domain* word ("portail", "صيدلية", "alertes")
        is a real signal, because those words are what the corpus is about.
        """
        if len(matched) >= 2:
            return True
        if not matched:
            return False
        probe = next(iter(matched))
        probe = probe[:5] if len(probe) >= 5 else probe
        return any(probe.startswith(stem) for stem in _DOMAIN_STEMS)

    @staticmethod
    def _prefer_script(
        hits: list[RetrievedChunk], variant: str
    ) -> list[RetrievedChunk]:
        preferred = _DARIJA_SCRIPT_DOCUMENT.get(variant)
        if not preferred:
            return hits
        matching = [hit for hit in hits if hit.document_id == preferred]
        return matching or hits

    @staticmethod
    def _sources(hits: list[RetrievedChunk]) -> tuple[AnswerSource, ...]:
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
        return tuple(sources)

    def answer(
        self,
        message: str,
        language: str,
        history: list[tuple[str, str]] | None = None,
        pending: str | None = None,
    ) -> AssistantReply:
        history = history or []
        analysis = analyze(message, language, history, pending)
        language = analysis.language
        variant = _answer_variant(language, message, history)
        # A subscription answer carries a frontend-controlled shortcut to the
        # Alerts-page form; the model cannot produce a link on its own.
        action = (
            "open_subscriptions"
            if analysis.intent
            in {"alerts_subscribe", "alerts_channel", "alerts_both", "alerts_choice", "unsubscribe"}
            else None
        )

        if not is_safe_request(message):
            return AssistantReply(
                message=safety_response(variant),
                provider="safety-guard",
                grounded=True,
                safety_notice=True,
            )

        intent = _small_talk_intent(message)
        if intent is not None:
            copy = _SMALL_TALK.get(variant, _SMALL_TALK["fr"])
            return AssistantReply(message=copy[intent], provider="small-talk", grounded=True)

        # "brit n3raf tanbihat" can mean "read them" or "subscribe": one
        # targeted question, in the language of the exchange, before searching.
        if analysis.intent == "alerts_choice":
            return AssistantReply(
                message=_CLARIFY_ALERTS.get(variant, _CLARIFY_ALERTS["fr"]),
                provider="clarify",
                grounded=True,
                pending="alerts_choice",
                action=action,
            )

        if _looks_unintelligible(message) and analysis.intent != "alerts_both":
            return AssistantReply(
                message=_CLARIFY.get(variant, _CLARIFY["fr"]),
                provider="clarify",
                grounded=True,
            )

        # From here on the message reaches retrieval and the provider: redact first.
        message = redact(message)
        history = [(role, redact(text)) for role, text in history]

        hits = self._prefer_script(self._retrieve(analysis, language), variant)
        # An off-topic question can share one word with a passage ("فريق" in a
        # meta note, "Maroc" in the title): one shared word is not a topic. A
        # follow-up that carries an action ("ma bghitch nلغيه") is not off-topic
        # even when the topic word lives in the previous turn.
        if (
            analysis.intent == "out_of_scope"
            and not analysis.pending
            and not self._grounds_off_topic(self._matched_tokens(analysis, hits))
        ):
            return AssistantReply(
                message=_REFUSALS.get(variant, _REFUSALS["fr"]),
                provider="rag-refusal",
                grounded=True,
            )
        if not hits:
            return AssistantReply(
                message=_REFUSALS.get(variant, _REFUSALS["fr"]),
                provider="rag-refusal",
                grounded=True,
            )

        text, provider_name = self._generate(
            analysis, message, language, hits, history, copy_language=variant
        )
        if not text.strip() and analysis.intent != "alerts_both":
            # Nothing quotable among the vector hits: a passage elsewhere in the
            # same language may still state the answer.
            rescued = self._lexical_rescue(analysis, language)
            if rescued:
                hits = self._prefer_script(rescued, variant)
                text, provider_name = self._generate(
                    analysis, message, language, hits, history, copy_language=variant
                )

        if not text.strip():
            return AssistantReply(
                message=_REFUSALS.get(variant, _REFUSALS["fr"]),
                provider="rag-refusal",
                grounded=True,
            )

        # The provider only reformulates approved passages, but a dosage or a
        # prescription can still slip through: check the answer before returning it.
        if not is_safe_answer(text):
            return AssistantReply(
                message=safety_response(variant),
                provider="safety-guard",
                grounded=True,
                safety_notice=True,
            )

        return AssistantReply(
            message=text,
            provider=provider_name,
            grounded=True,
            sources=self._sources(hits),
            action=action,
        )
