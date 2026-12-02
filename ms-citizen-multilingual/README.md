# ms-citizen-multilingual

| Information | Valeur |
| :--- | :--- |
| Service Name | `ms-citizen-multilingual` |
| Groupe | G2 — Veille Sanitaire & Citoyens |
| Rôle fonctionnel | Diffusion d'alertes territoriales validées et interfaces citoyennes multilingues (Arabe, Darija, Amazigh, Français) avec gestion du consentement. |
| IP Proxmox | `192.168.1.12` |
| Port | `8005` |
| Route API Gateway | `/api/v1/citizen/**` |

## Stack initiale

- Python 3.12
- FastAPI + Pydantic Settings
- Uvicorn
- React + TypeScript + Vite pour le portail citoyen
- Docker Compose local sur le port `8005`

## Démarrage local

```powershell
Copy-Item .env.example .env
py -3.12 -m venv .venv
\.venv\Scripts\python -m pip install -r requirements-dev.txt
\.venv\Scripts\python -m uvicorn app.main:app --reload --port 8005
```

Documentation OpenAPI : `http://localhost:8005/docs`.

Portail frontend : `http://localhost:5173`.

## Démarrage Docker

```powershell
Copy-Item .env.example .env
docker compose up --build
```

Les endpoints publics sont des contrats de base. Les adaptateurs Pharmacy Sentinel,
notification et persistance restent volontairement non implémentés tant que leurs
contrats interservices ne sont pas validés. Les recherches retournent donc une liste
vide au lieu d'inventer des pharmacies, médicaments ou alertes.

## Endpoints initiaux

- `GET /health`, `GET /ready`, `GET /info`
- `GET /api/v1/citizen/pharmacies`
- `GET /api/v1/citizen/medications?query=...`
- `GET /api/v1/citizen/alerts`
- `POST /api/v1/citizen/subscriptions`
- `POST /api/v1/citizen/assistant/chat`

## IA

Le module `app/ai/` contient l'assistant citoyen, la validation de sécurité et
le provider Groq. Le chatbot est limité par un RAG qui ne récupère que la
documentation validée du portail, ses fonctionnalités exposées, ses contrats
publics et ses contenus approuvés. Il ne doit pas répondre comme un chatbot
médical généraliste et ne doit jamais inventer une fonctionnalité ou une alerte.
## Documentation du projet et du RAG

- [Documentation liée et sources](docs/README.md)
- [Catalogue des endpoints](docs/rag/source-catalog.md)
- [Capacités du portail](docs/rag/site-capabilities.md)
- [Périmètre du chatbot Groq + RAG](docs/rag/chatbot-scope.md)
- [Manifest des sources RAG](docs/rag/knowledge-manifest.json)
