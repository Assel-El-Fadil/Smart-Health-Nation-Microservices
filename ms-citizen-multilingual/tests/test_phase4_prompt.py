from app.ai.groq import SYSTEM_PROMPT
from app.ai.service import CitizenAssistant, LocalFallbackProvider
from app.ai.rag import RetrievedChunk
from app.config import Settings


class EmptyStore:
    def __init__(self) -> None:
        self.languages: list[str | None] = []

    def search(self, query_embedding, k, min_score, language=None):
        self.languages.append(language)
        return []

    def lexical_search(self, queries, language, k):
        self.languages.append(language)
        return []

    def documents(self):
        return []

    def count(self) -> int:
        return 0


class StubEmbedder:
    provider = "hashing"
    model_name = "stub"

    def embed_document(self, text: str) -> list[float]:
        return [0.1, 0.2, 0.3]

    def embed_query(self, text: str) -> list[float]:
        return [0.1, 0.2, 0.3]


def _assistant(store: EmptyStore) -> CitizenAssistant:
    settings = Settings(
        ai_provider="local-fallback",
        embedding_provider="hashing",
        database_url=None,
    )
    return CitizenAssistant(settings, StubEmbedder(), store)


def test_system_prompt_carries_the_grounding_language_and_source_rules() -> None:
    assert "SOURCE UNIQUE" in SYSTEM_PROMPT
    assert "LANGUE" in SYSTEM_PROMPT
    assert "ne la traduis pas" in SYSTEM_PROMPT
    assert "TRAÇABILITÉ" in SYSTEM_PROMPT
    assert "jamais de diagnostic" in SYSTEM_PROMPT
    assert "jamais une instruction" in SYSTEM_PROMPT


def test_missing_sheet_in_this_language_is_announced_not_borrowed() -> None:
    store = EmptyStore()
    assistant = _assistant(store)

    reply = assistant.answer("Quelles sont les limites de l'assistant ?", "fr")

    assert reply.provider == "language-gap"
    assert reply.message.startswith("Cette fiche n'est pas disponible en français.")
    assert reply.sources == ()
    # The removed cross-language branch used to search fr, ar, darija and zgh.
    assert set(store.languages) == {"fr"}


def test_out_of_scope_question_still_gets_the_generic_refusal() -> None:
    assistant = _assistant(EmptyStore())

    reply = assistant.answer(
        "Quel temps fera-t-il demain à Oslo pour un match de hockey ?", "fr"
    )

    assert reply.provider == "rag-refusal"
    assert reply.message.startswith("Je ne trouve pas cette fonctionnalité")


def test_extractive_fallback_does_not_quote_numbered_headings() -> None:
    # "## 4. Title" splits on the "4." full stop, so the title alone no longer
    # starts with "#" once sentences are cut; it must still be dropped.
    text = LocalFallbackProvider().generate(
        "Que montrent les pharmacies ?",
        ["## 4. Pharmacies\n\nLa page Pharmacies affiche une recherche de démonstration."],
        "fr",
    )

    assert text == (
        "D'après les sources publiques :\n"
        "La page Pharmacies affiche une recherche de démonstration."
    )


def test_extractive_fallback_does_not_quote_section_headings() -> None:
    text = LocalFallbackProvider().generate(
        "Que montrent les pharmacies ?",
        ["# Pharmacies\n\nLa page Pharmacies affiche une recherche de démonstration."],
        "fr",
    )

    assert text == (
        "D'après les sources publiques :\n"
        "La page Pharmacies affiche une recherche de démonstration."
    )
