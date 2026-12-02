# Catalogue des endpoints et fonctionnalités

Ce catalogue est destiné au RAG. Le chatbot doit respecter la colonne Statut.

## Citizen Layer — code actuel

| Endpoint | Méthode | Statut | Fonction |
|---|---:|---|---|
| /health | GET | IMPLEMENTÉ | Vérifier que le service est actif |
| /ready | GET | IMPLEMENTÉ | Vérifier que le service est prêt |
| /info | GET | IMPLEMENTÉ | Lire le nom, la version et l'environnement |
| /docs | GET | IMPLEMENTÉ | Documentation OpenAPI FastAPI |
| /api/v1/citizen/pharmacies | GET | SQUELETTE | Recherche publique ; retourne actuellement une liste vide en attendant Sentinel |
| /api/v1/citizen/medications | GET | SQUELETTE | Recherche publique ; catalogue à brancher |
| /api/v1/citizen/alerts | GET | SQUELETTE | Alertes publiques ; source validée à brancher |
| /api/v1/citizen/subscriptions | POST | PROTOTYPE | Souscription en mémoire avec statut de vérification |
| /api/v1/citizen/assistant/chat | POST | PROTOTYPE | Assistant avec garde-fou et fallback local ; RAG/Groq à brancher |

Sources : [main.py](../../app/main.py), [routers.py](../../app/routers.py), [assistant_router.py](../../app/assistant_router.py).

## Pharmacy Sentinel — état réel

| Endpoint | Statut | Fonction |
|---|---|---|
| /api/v1/sentinel/pharmacies | NON IMPLÉMENTÉ | Le contrôleur existe mais n'expose actuellement aucune méthode |
| /api/v1/sentinel/** | ROUTE GATEWAY | Préfixe prévu par la Gateway, pas une preuve qu'un endpoint existe |

Sources : [PharmacyController.java](../../../ms-pharmacy-sentinel/src/main/java/ma/healthnation/pharmacy/controller/PharmacyController.java), [README Pharmacy Sentinel](../../../ms-pharmacy-sentinel/README.md).

## Endpoints cibles non disponibles

| Endpoint cible | Origine | Statut |
|---|---|---|
| /api/v1/sentinel/signalements | Conception G2 | À DÉVELOPPER |
| /api/v1/sentinel/pharmacies?province= | Conception G2 | À CONTRACTUALISER |
| /api/v1/citizen/alertes | Échange A2 | À CONTRACTUALISER |
| /api/v1/citizen/sessions | Spécification Citizen | À DÉVELOPPER |
| /api/v1/citizen/sessions/{id}/messages | Spécification Citizen | À DÉVELOPPER |
| /api/v1/citizen/alertes?province=&langue= | Spécification Citizen | À DÉVELOPPER |
| /api/v1/citizen/services | Proposition d'annuaire | PROPOSITION |
| /api/v1/citizen/auth/redirect | Portail et rôles G1 | À ALIGNER AVEC G1 |

Le chatbot doit dire « disponible » uniquement pour IMPLEMENTÉ. Pour SQUELETTE, PROTOTYPE ou À DÉVELOPPER, il doit dire que la fonctionnalité est prévue ou en cours.

