from .service import AssistantReply


class GeminiTextProvider:
    """Reserved adapter for Gemini Flash-Lite.

    The provider is intentionally not called until API credentials, quotas and
    the validated public-health grounding source are configured.
    """

    name = "gemini-flash-lite"

    def answer(self, message: str, language: str) -> AssistantReply:
        raise NotImplementedError(
            "Gemini provider is not configured; use the local fallback for now."
        )

