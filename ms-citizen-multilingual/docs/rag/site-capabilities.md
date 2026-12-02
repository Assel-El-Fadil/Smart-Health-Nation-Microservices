# Capacités du portail citoyen

## Disponible dans le prototype frontend

- Accueil public centralisé.
- Changement entre français, arabe, Darija et Amazigh.
- Maquette d'alertes par province.
- Maquette de recherche de pharmacies avec filtres ville, médicament et ouverture.
- Assistant flottant accessible depuis toutes les pages.
- Interface RTL pour l'arabe et l'Amazigh.

## Disponible dans le backend

- /health, /ready, /info et /docs.
- Endpoints squelettes pour pharmacies, médicaments et alertes.
- Souscription de notification en mémoire.
- Garde-fous de sécurité de l'assistant.
- Adaptateur Groq préparé, sans appel par défaut tant que le RAG validé n'est pas branché.

## À développer

- PostgreSQL, migrations Alembic et pgvector.
- Documents de connaissance versionnés et approuvés.
- Recherche RAG avec citations.
- Connexion à Pharmacy Sentinel.
- Réception A2 des alertes validées.
- Sessions citoyennes et consentement complet.
- Canaux SMS et vocal simulés.
- Authentification G1/Keycloak.
- Redirection vers les espaces selon le rôle actif.
- Choix du rôle pour les utilisateurs multirôles.

## Explicitement exclu

- Diagnostic médical.
- Prescription ou dosage.
- Modification d'un traitement.
- Accès aux dossiers patients.
- Stockage de l'identité ou du texte complet des conversations.
- Publication automatique d'une alerte algorithmique.
- Invention d'un endpoint externe.

