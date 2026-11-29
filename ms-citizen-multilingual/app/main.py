from uuid import uuid4

from fastapi import FastAPI, Request
from fastapi.middleware.cors import CORSMiddleware
from fastapi.responses import JSONResponse

from .config import get_settings
from .assistant_router import router as assistant_router
from .routers import router

settings = get_settings()

app = FastAPI(
    title="Multilingual Citizen Layer",
    description=(
        "Public, multilingual access layer for validated health information, "
        "pharmacy orientation and citizen alert subscriptions."
    ),
    version=settings.app_version,
)

app.add_middleware(
    CORSMiddleware,
    allow_origins=settings.allowed_origins,
    allow_credentials=False,
    allow_methods=["GET", "POST", "OPTIONS"],
    allow_headers=["Content-Type", "Accept", "X-Request-ID"],
)


@app.middleware("http")
async def request_context(request: Request, call_next):
    request_id = request.headers.get("X-Request-ID", str(uuid4()))
    response = await call_next(request)
    response.headers["X-Request-ID"] = request_id
    return response


@app.get("/health", tags=["operations"])
def health() -> dict[str, str]:
    return {"status": "UP", "service": settings.app_name}


@app.get("/ready", tags=["operations"])
def ready() -> dict[str, str]:
    return {"status": "READY", "service": settings.app_name}


@app.get("/info", tags=["operations"])
def info() -> dict[str, str]:
    return {
        "service": settings.app_name,
        "version": settings.app_version,
        "environment": settings.environment,
    }


@app.exception_handler(Exception)
async def unhandled_exception_handler(_: Request, __: Exception) -> JSONResponse:
    return JSONResponse(status_code=500, content={"detail": "Internal server error"})


app.include_router(router)
app.include_router(assistant_router)

