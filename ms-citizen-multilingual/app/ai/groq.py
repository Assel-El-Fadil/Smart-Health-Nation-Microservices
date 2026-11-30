import json
from urllib import request

from .service import AssistantReply


class GroqProvider:
    """Groq adapter reserved for grounded RAG answers.

    The caller must provide approved context. The provider is not enabled by
    default until the RAG index and prompt policy are configured.
    """

    name = "groq"

    def __init__(self, api_key: str, model: str) -> None:
        self.api_key = api_key
        self.model = model

    def answer(self, message: str, language: str, context: list[str]) -> AssistantReply:
        if not context:
            raise ValueError("Groq requires approved RAG context")

        prompt = (
            "Answer only from the supplied context. If the answer is absent, say "
            "that the information is unavailable. Never diagnose, prescribe, or "
            "invent site features. Respond in the requested language.\n\n"
            f"Language: {language}\nQuestion: {message}\nContext:\n"
            + "\n---\n".join(context)
        )
        payload = json.dumps({
            "model": self.model,
            "messages": [{"role": "user", "content": prompt}],
            "temperature": 0.1,
        }).encode("utf-8")
        req = request.Request(
            "https://api.groq.com/openai/v1/chat/completions",
            data=payload,
            headers={
                "Authorization": f"Bearer {self.api_key}",
                "Content-Type": "application/json",
            },
            method="POST",
        )
        with request.urlopen(req, timeout=20) as response:
            data = json.load(response)

        text = data["choices"][0]["message"]["content"]
        return AssistantReply(
            message=text,
            provider=self.name,
            grounded=True,
        )

