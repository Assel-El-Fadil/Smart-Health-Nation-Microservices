# Verification actuelle

Bilan complet : [refonte professionnelle](refonte-professionnelle.md).

- mvnw -B -ntp test : BUILD SUCCESS, 61 tests backend, aucun echec/erreur.
- Vitest : 31 tests frontend, aucun echec/erreur.
- mvnw -B -ntp -DskipTests package : JAR executable genere apres la suite reussie.
- Chrome avec microphone simule : WebM 34 115 octets ; duree du hook ET du lecteur visible 2,511 s ; pause/reprise, lecture et reenregistrement verifies.
- Chrome desktop/tablette : trois etapes, neuf champs, panneau IA, PDF, transcription repliable, aucun debordement horizontal.
- XAMPP : V1/V2/V3 appliquees ; parcours de test du meme module sur 8016 en mode mock, sans suppression de donnees.
- PDF Consultation et SOAP ouverts/rendus, texte/accents/pagination et statut brouillon/valide verifies.
- Groq reel sur le backend actif : echec 502 avec refus d'authentification/permissions ; aucune proposition reelle retournee. Ce blocage externe demeure. Aucun succes live de la nouvelle version n'est annonce.

Les sources, captures, WAV, PDF et scripts de QA restent dans target ignore par Git. L'instance QA temporaire est arretee apres verification ; le backend reel et l'apercu utilisateur sont conserves. Aucun commit/push.