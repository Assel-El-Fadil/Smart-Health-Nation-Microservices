from fastapi import APIRouter

from .ai.service import CitizenAssistant
from .models import AssistantRequest, AssistantResponse

router = APIRouter(prefix="/api/v1/citizen/assistant", tags=["assistant"])
assistant = CitizenAssistant()


@router.post("/chat", response_model=AssistantResponse)
def chat(payload: AssistantRequest) -> AssistantResponse:
    reply = assistant.answer(payload.message, payload.language.value)
    return AssistantResponse(
        message=reply.message,
        provider=reply.provider,
        grounded=reply.grounded,
        safety_notice=reply.safety_notice,
    )

