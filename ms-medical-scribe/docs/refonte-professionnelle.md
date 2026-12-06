# Refonte Medical Scribe — bilan du 5 decembre 2026

## Audit et causes distinguees

Le module actuel dispose bien des endpoints de transcription, generation, reformulation, sauvegarde, validation et PDF. Le backend actif audite annonce huit rubriques et les routes de la livraison precedente. La reformulation n'etait donc pas seulement un bouton sans handler.

Test reel sur le document fictif connu 638a7a8a-575c-48f1-a8a3-389be10476b6 : POST reformulate renvoie HTTP 502, detail Authentification Groq refusee. Aucune proposition retournee. Un autre test STT reel sur un WAV fictif echoue avec AI_AUTH. La configuration active est refusee par Groq ; la reponse masquee de cette ancienne version regroupe 401 et 403, elle ne permet pas d'affirmer laquelle des deux causes s'applique. La nouvelle version distingue cle invalide et acces au modele interdit. Une cle privee valide et les permissions appropriees restent necessaires : aucune cle exposee n'est reutilisee par les outils.

Autres problemes verifies :

- Quatre etapes et commandes audio permanentes, dont plusieurs normalement indisponibles mais presentees sans contexte.
- Mode de reformulation unique, declenche immediatement, sans choix de concision/precision/terminologie ni action de retry dans le panneau.
- Transcription trop importante visuellement, editeur disperse dans de grandes zones de formulaire.
- UUID complets, revisions et dates techniques d'expiration visibles au medecin ; avertissement G4 permanent sur tous les ecrans.
- PDF precedent utilisable mais pas de choix Consultation/SOAP, ni bloc medico-administratif bien aligne.
- Verification de duree du WebM dans un lecteur temporaire uniquement : le lecteur affiche pouvait encore montrer 0:00/Infinity.
- Pas d'attestation enregistree des donnees fictives avant les appels IA reels.

Pause et Reprendre grises APRES arret etaient normales : un MediaRecorder termine ne peut pas etre repris. Les commandes sont maintenant affichees seulement dans l'etat ou elles s'appliquent.

## References fonctionnelles consultees

- [Dragon Copilot — parcours de documentation](https://support.microsoft.com/en-us/dragon-copilot/physicians/current/core-workflow-home) : capture, relecture/correction et finalisation distingues.
- [Nabla](https://www.nabla.com/) : priorite a la documentation clinique et au travail du medecin, plutot qu'a une interface technique de modele IA.
- [SOAP Notes — NCBI Bookshelf](https://www.ncbi.nlm.nih.gov/sites/books/NBK482263/) : Subjective, Objective, Assessment, Plan. Ici, le modele sert a presenter les faits existants ; il ne cree pas de diagnostic.

Aucun logo, contenu commercial ou ecran proprietaire copie. La palette teal, React, le header G5 et les routes internes du module sont conserves. Aucun frontend commun/sidebar partagee n'est present dans les fichiers accessibles ; aucune navigation d'un autre module n'a donc ete inventee ou modifiee.

## Nouveau parcours et actions

1. Dictee et transcription : consultation, autorisations, demarrer, pause/reprendre, terminer, lecteur, recommencer/transcrire. Transcription editable et sauvegardee avant redaction.
2. Redaction et correction : document principal large, source repliable, Enregistrer / Reformuler / Apercu. La correction d'une transcription reste accessible et invalide explicitement l'ancien brouillon.
3. Verification et finalisation : document lisible, confirmation medicale, validation, PDF et information G4 au bon endroit.

Au repos, une seule commande de dictee ; pendant l'enregistrement, Pause et Terminer ; pendant la pause, Reprendre et Terminer ; apres arret, lecteur, Recommencer et Transcrire. Un lecteur WebM de duree inconnue est repositionne temporairement vers sa fin pour etablir sa duree, puis remis a zero, comme le lecteur de verification du hook. Aucun Resume d'un fichier finalise. Les protections precedentes (Blob non vide, MIME, signature serveur, duree, limites, nettoyage) sont conservees.

Les actions sans resultat utile ont ete retirees de l'ecran principal ou deplacees : UUID/expiration supprimes, historique secondaire, publication G4 simulee cachee dans une section de test apres validation. Les commandes necessitant un etat non atteint ne sont plus mises en avant. Les indicateurs de progression restent visibles pour rendre le parcours comprehensible.

## Reformulation reelle implementee

Le panneau propose IMPROVE, CONCISE, DETAILED et TERMINOLOGY, plus un perimetre (document entier ou une rubrique). Ces valeurs sont validees par un enum Java ; un objectif redactionnel specifique est ajoute au message system Groq. Le modele reste openai/gpt-oss-120b en mode real.

POST /api/v1/scribe/jobs/{id}/reformulate : currentDraft, section facultative et style facultatif (IMPROVE par defaut). JSON Schema strict, neuf champs requis et controles Java. Les six champs historiques et les ajouts precedents sont conserves ; examens_complementaires est ajoute avec Non precise par defaut pour les documents historiques.

Pour une seule section, seuls son texte et la transcription utile sont envoyes comme donnees de redaction ; les autres rubriques sont preservees exactement cote serveur. Les rubriques deja Non precise ou Non renseigne ne sont pas remplies par une reformulation, meme si le fournisseur propose une information inventee. Les faits deja renseignes restent soumis a la verification du medecin : une validation structurelle ne garantit pas leur exactitude.

La proposition est comparee au texte du medecin. Appliquer modifie le formulaire, pas la base automatiquement ; Enregistrer conserve ensuite cette version. Conserver mon texte et Annuler ne changent rien. Une erreur garde le panneau et les corrections, avec Reessayer. Les modifications du medecin ne sont jamais remplacees silencieusement. Un document valide refuse la reformulation ; utiliser une nouvelle revision a revalider.

La version technique sert a If-Match et n'est plus affichee comme un numero de version clinique. Le navigateur protege la fermeture avec des modifications, et les actions de rechargement/quitter demandent confirmation. Les changements de presentation et d'attestation peuvent aussi verifier If-Match afin de ne pas rebaser silencieusement une correction concurrente.

## Deux modeles documentaires

CONSULTATION : motif, histoire, antecedents/allergies si connus, examen clinique, examens complementaires si dictes, evaluation, prise en charge, suivi et conclusion justifiee. Les rubriques facultatives non renseignees sont omises du document final ; motif et evaluation restent explicites.

SOAP : S regroupe motif/histoire/antecedents, O examen/examens complementaires, A evaluation/conclusion existante, P prise en charge/suivi. Les quatre rubriques restent presentes ; une rubrique sans faits porte Non precise. Il ne s'agit pas d'une nouvelle inference IA.

PUT /jobs/{id}/presentation avec template=CONSULTATION ou SOAP enregistre le choix. Il est relu apres rechargement, copie dans une revision et verrouille apres validation. V3 ajoute seulement report_template et fictitious_data_confirmed_at dans scribe_jobs. Aucune nouvelle table clinique, aucun effacement de donnees ou changement d'une migration deja appliquee.

ClinicalDocument/ReportEditor reutilisent les memes champs et regroupements dans l'interface. ReportPresentationService fournit le regroupement au PDF. L'apercu HTML signale les corrections non sauvegardees ; le vrai PDF provient exclusivement de la version enregistree et son export est bloque tant que le formulaire differe.

## PDF institutionnel

PDFBox existant conserve, sans nouvelle dependance lourde. A4 portrait, police embarquee avec accents, marges regulieres, titre Consultation ou SOAP, etablissement/service, bloc patient/consultation a deux colonnes, reference documentaire stable et date francaise, sections sobres, separateurs discrets et pied de page administratif pagine.

Avant validation : BROUILLON - NON VALIDE. Apres : COMPTE RENDU VALIDE avec identite/date serveur du validateur. Aucune signature manuscrite, aucun cachet ou certificat invente. Mention Document de demonstration - donnees fictives. Pas de grandes cartes React dans le PDF. Les paragraphes et mots longs sont repartis sans tronquer les faits.

GET /jobs/{id}/pdf?download=false (apercu) ou true (telechargement), authentification/ownership et expiration controles. Aucun appel G4. Nom de fichier a UUID sans nom patient/INS. Le contenu valide est fige ; une revision n'alterera pas l'ancien document. La date administrative de generation peut varier lorsque le PDF est regenere.

## Donnees de sante et securite

ExternalAiDataPolicy refuse les appels IA reels en dehors du local/test ou pour une consultation qui n'est pas classee fictive dans le catalogue serveur. Une attestation explicite est requise par POST /jobs/{id}/data-use et horodatee par le serveur avant audio/generation/reformulation. La case ne constitue pas le consentement de partage G4.

Ce mecanisme verifie classification et attestation, pas le contenu semantique d'un audio arbitraire. Il ne remplace pas une DLP et ne peut pas prouver qu'un utilisateur n'a pas faussement declare des informations reelles comme fictives. Aucun chemin institutionnel pour donnees reelles n'est active : contrats, autorisations et integration G1/G4 restent a fournir avant cet usage.

Acces medecin et proprietaire, droits de consultation/etablissement fictifs dans le catalogue local, roles Reception refuses et exports controles. Pas de cle dans React/Git/logs, pas de texte clinique journalise par le code. Audio transitoire, contenu clinique masque/expurge selon le TTL existant. Les identifiants et metadonnees d'audit sont conserves selon la politique a finaliser. Hors local, aucune identite fictive activee par defaut.

## Tests effectivement executes

- Backend : 61 tests, 0 echec, 0 erreur (21 clients HTTP Groq simules, 36 workflow/JPA/Flyway/PDF et 4 politique de donnees).
- Frontend : 31 tests, 0 echec, 0 erreur (24 interface/commandes/presentation et 7 machine audio).
- JAR executable : mvnw -B -ntp -DskipTests package, BUILD SUCCESS, apres les tests.
- Chrome, vrai MediaRecorder avec microphone simule : WebM de 34 115 octets, duree 2,511 s ; lecteur visible egalement 2,511 s ; lecture a 0,657 s ; pause/compteur stable, resume et reenregistrement reussis. Pas une certification du microphone physique de l'utilisateur.
- Chrome desktop 1440 px et tablette 820 px : neuf champs, trois etapes, panneau de reformulation, refus, previsualisation PDF, transcription repliable ; aucune fuite horizontale, editeur sur une colonne en tablette. Captures inspectees.
- XAMPP MariaDB, instance temporaire 8016 du meme module en mode mock : sauvegarde, proposition sans sauvegarde automatique, modeles Consultation et SOAP, PDF brouillon et valide telechargeables, publication avant validation refusee 409 et revision distincte.
- PDF SOAP ouvert et rasterise ; PDF Consultation brouillon/valide ouverts et texte extrait ; accents et pages multiples verifies. Captures PDF inspectees.
- Test reel du backend actif 8015 : transcription puis reformulation directe sur une source synthetique fictive connues -> refus d'authentification Groq. Aucun succes reel de cette nouvelle evolution n'est annonce. La cle n'a pas ete lue/extrayee. Les tests de generation/reformulation avec reponses fournisseur sont reproductibles mais ne remplacent pas un essai live avec configuration valide.

Les tests reels Whisper/GPT reussis de la livraison precedente restent dans son historique ; ils ne remplacent pas le resultat d'echec observe avec la configuration actuellement active.

## Lancement et verification

```powershell
cd C:\Users\user\Desktop\smart-health\Smart-Health-Nation-Microservices\ms-medical-scribe
.\docs\start-local.ps1 -AiMode real
# Dans une autre console, si l'apercu n'est pas deja actif :
.\docs\start-preview.ps1
# Tests :
.\mvnw.cmd -B -ntp test
.\docs\test-frontend.ps1
```

Le lanceur accepte Entree pour root XAMPP puis demande le mot de passe et une cle Groq privee valide avec saisie masquee. La cle deja exposee ne doit pas etre reutilisee. La nouvelle version distingue erreurs de cle et de permission sur le modele. Il faut redemarrer le backend pour charger les nouveaux endpoints et V3, puis recharger http://127.0.0.1:5173 avec Ctrl+F5 si necessaire. GROQ_API_KEY et SCRIBE_AI_MODE restent des variables backend, jamais des reglages de l'ecran medecin.

Scenario : nouvelle consultation fictive, deux confirmations de test, demarrer/pause/reprendre/terminer, ecouter/transcrire, corriger/enregistrer, rediger, choisir le modele, reformuler avec un style, accepter ou refuser, enregistrer, verifier, confirmer/valider, telecharger le PDF. Pour le live, corriger d'abord le refus d'authentification Groq constate.

G4 reste simule et n'est explique qu'apres validation, au niveau du dossier medical. Aucun vrai DPI n'est annonce. Hospital Discharge conserve le port de retour existant, sans nouvelle route partenaire inventee. Le frontend commun et les contrats d'authentification G1 manquent toujours ; l'apercu monte le meme composant dans le module, sans nouvelle application. MySQL 8 cible reste a verifier : environnement effectif XAMPP MariaDB et H2. JDK 25 execute une compilation release 21 ; runtime JDK 21 non verifie ici.