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

    The default provider is a deterministic local fallback. A Gemini adapter can
    be added behind this interface without changing the HTTP contract.
    """

    def answer(self, message: str, language: str) -> AssistantReply:
        if not is_safe_request(message):
            return AssistantReply(
                message=safety_response(language),
                provider="safety-guard",
                grounded=True,
                safety_notice=True,
            )

        return AssistantReply(
            message=(
                "Je peux vous aider à consulter les alertes publiques, "
                "chercher une pharmacie ou orienter votre demande. "
                "Précisez votre ville ou votre province."
            ),
            provider="local-fallback",
            grounded=True,
        )

