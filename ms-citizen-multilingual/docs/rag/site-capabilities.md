# Capacités du portail citoyen

## Disponible dans le prototype frontend

- Accueil public centralisé.
- Changement entre français, arabe, Darija et Amazigh.
- Page d'alertes par province alimentée par l'API publique : le portail ne reçoit pas encore de flux direct, et une page vide ne prouve pas qu'aucune alerte n'existe.
- Maquette de recherche de pharmacies avec filtres ville, médicament et ouverture.
- Assistant flottant accessible depuis toutes les pages.
- Formulaire d'abonnement aux alertes sur la page Alertes : zone de démonstration, langue de réception, canal, confirmation et statut renvoyé par le serveur (web actif immédiatement, autres canaux en attente de vérification).
- Gestion de l'abonnement en cours (statut, désabonnement) et affichage des notifications web simulées dans « Mes notifications ».
- Carte de démonstration pour générer une alerte test clairement identifiée comme synthétique et simulée.
- Interface RTL pour l'arabe et la Darija en écriture arabe ; l'amazigh (tifinagh) reste en lecture gauche-droite.
- Affichage des sources citées sous les réponses de l'assistant.

## Disponible dans le backend

- /health, /ready, /info et /docs.
- Endpoints squelettes pour pharmacies, médicaments et alertes.
- Assistant RAG : recherche vectorielle dans les documents approuvés, réponses sourcées et refus hors périmètre.
- Embeddings hors ligne déterministes (384 dimensions), avec option fastembed multilingue.
- Génération Groq optionnelle ; repli extractif local sans clé.
- Persistance PostgreSQL 16 + pgvector, avec repli en mémoire si la base est absente.
- Abonnements aux alertes avec consentement : le canal web est ACTIVE dès l'enregistrement, SMS, email et push restent PENDING_VERIFICATION ; lecture limitée au navigateur propriétaire via un jeton citoyen.
- Canaux web, SMS, email et push simulés via les abonnements ; aucun envoi réel, numéro non conservé.
- Traitement d'une alerte validée : notification unique pour chaque abonnement ACTIVE de la même zone (rejeu sans doublon) ; aucun envoi pour un abonnement en attente, une autre zone ou un abonnement supprimé.
- Garde-fous de sécurité de l'assistant.

## Prévu, pas encore disponible

- La connexion au service Pharmacy Sentinel n'est pas encore active : les alertes validées ne sont pas encore reçues.
- Il n'y a pas encore de sessions citoyennes ni de consentement complet.
- La connexion à un compte (authentification) n'est pas encore disponible.
- La redirection vers un espace selon le rôle actif n'existe pas encore.
- Le choix du rôle pour les utilisateurs multirôles n'existe pas encore.

## Ce qui n'est pas proposé

- Diagnostic médical.
- Prescription ou dosage.
- Modification d'un traitement.
- Accès aux dossiers patients.
- Stockage de l'identité ou du texte complet des conversations.

