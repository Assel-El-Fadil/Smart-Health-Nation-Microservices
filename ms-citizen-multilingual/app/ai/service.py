from dataclasses import dataclass

from .safety import is_safe_request, safety_response


@dataclass(frozen=True)
class AssistantReply:
    message: str
    provider: str
    grounded: bool
    safety_notice: bool = False


class CitizenAssistant:
    """Application-facing AI service.

    The default provider is a deterministic local fallback. Groq will be called
    only after the approved RAG context is available and the provider is enabled.
    """

    def answer(self, message: str, language: str) -> AssistantReply:
        if not is_safe_request(message):
            return AssistantReply(
                message=safety_response(language),
                provider="safety-guard",
                grounded=True,
                safety_notice=True,
            )

        messages = {
            "fr": "Je peux vous aider à consulter les alertes publiques, chercher une pharmacie ou orienter votre demande. Précisez votre ville ou votre province.",
            "ar": "يمكنني مساعدتك في الاطلاع على التنبيهات العمومية والبحث عن صيدلية وتوجيه طلبك. حدد مدينتك أو إقليمك.",
            "darija": "نقدر نعاونك تشوف التنبيهات العمومية، تقلب على صيدلية ولا نوجهوك. قول لينا المدينة ولا الإقليم ديالك.",
            "zgh": "ⵣⵎⵔⵖ ⴰⴷ ⴽ ⵙⵙⵏⵖ ⵉⵙⵍⴰⵏ، ⴰⴷ ⵜⴰⴼⴷ ⵜⵉⵎⵙⵙⵉⵔⵜ ⵏⵉⵖ ⴰⴷ ⴽ ⵙⵙⵏⵖ ⴰⵙⵏⴰⵡ. ⵙⵙⵏ ⵜⵎⴷⵉⵏⵜ ⵏⵉⵖ ⴰⵎⵏⵣⵡⵉ ⵏⵏⴽ."
        }
        return AssistantReply(
            message=messages.get(language, messages["fr"]),
            provider="local-fallback",
            grounded=True,
        )

