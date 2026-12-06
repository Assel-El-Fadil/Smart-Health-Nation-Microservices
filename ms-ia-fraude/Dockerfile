FROM python:3.12-slim

ENV PYTHONDONTWRITEBYTECODE=1 PYTHONUNBUFFERED=1
WORKDIR /app

COPY ms-ia-fraude/requirements*.txt ./ms-ia-fraude/
RUN python -m pip install --no-cache-dir \
    -r ms-ia-fraude/requirements-kafka.txt \
    -r ms-ia-fraude/requirements-postgres.txt

COPY ms-ia-fraude/*.py ./ms-ia-fraude/
COPY doc/payloads/ ./doc/payloads/
COPY ms-ia-fraude/app/ ./ms-ia-fraude/app/
COPY ms-ia-fraude/demo.html ms-ia-fraude/schema_historique.sql ./ms-ia-fraude/

USER 10001:10001
EXPOSE 8003

CMD ["python", "-m", "uvicorn", "main:app", "--app-dir", "ms-ia-fraude", "--host", "0.0.0.0", "--port", "8003"]
