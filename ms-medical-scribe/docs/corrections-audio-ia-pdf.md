# Corrections audio, redaction IA et PDF — 5 decembre 2026

## Causes identifiees

1. Le frontend canRecord et le backend authorizeRecording/audio autorisaient seulement CREATED et TRANSCRIPTION_FAILED. Apres transcription ou brouillon, Reenregistrer et Transcrire restaient donc bloques, meme avant validation.
2. Le hook considerait tout Blob non vide comme un enregistrement termine, sans verifier sa lecture et sa duree. Un conteneur WebM avec duree absente/infinie pouvait apparaitre a 0:00 dans le lecteur.
3. Les etats locaux ne distinguaient pas permission, finalisation, upload, transcription et erreur. Les erreurs pouvaient laisser des commandes dans un etat sans lien avec MediaRecorder.
4. L'adoption automatique des reponses de job pouvait remplacer des corrections locales lors d'une erreur ou d'une simple autorisation de micro.

## Corrections implementees

La machine locale possede idle, requesting_permission, recording, paused, stopped, uploading, transcribing, transcribed et error. La finalisation est un sous-traitement bloque jusqu'au dernier dataavailable, a l'evenement stop et a la validation de lecture/duree. Pause et Reprendre ne sont actifs que dans leurs etats respectifs. Apres arret, Reprendre reste volontairement desactive : utiliser Reenregistrer.

MediaRecorder negocie un MIME supporte ; AudioContext est repris et AnalyserNode dessine le signal reel. Les pistes, frames, timers, listeners et URL Blob sont liberes. Un enregistrement de duree zero, illisible, vide ou trop volumineux n'est pas transcribable. La duree Infinity de certains WebM est resolue par recherche de la fin du flux ; si elle reste non verifiable, l'interface signale une erreur recuperable et bloque l'upload.

Un reenregistrement demande confirmation avant effacement de l'audio local. La transcription et le brouillon sauvegardes ne sont remplaces qu'apres succes du STT, avec replaceExisting=true explicite. Si Groq echoue, leur contenu et le statut clinique precedent sont conserves. L'API d'autorisation et les erreurs ne suppriment plus les corrections non sauvegardees du medecin.

Les fichiers audio recus ne sont pas conserves par le backend. Les WAV et WebM de QA generes dans target sont des donnees fictives de test, distinctes du stockage applicatif.

## Redaction et reformulation

Le modele reste openai/gpt-oss-120b, via Groq, avec schema JSON strict et validation Java. Les six champs historiques gardent leurs noms ; antecedents_allergies et conclusion_clinique s'ajoutent avec Non precise par defaut pour les anciens brouillons. Aucune migration ni nouvelle table n'est necessaire : draft_content contient deja du JSON.

Le message system exige une redaction medicale professionnelle, la correction de langue, la conservation des faits/negations/incertitudes/dates/valeurs/unites/posologies et l'absence d'inference clinique nouvelle. La conclusion ne peut que resumer des faits fournis. Ce prompt ne prouve pas l'exactitude clinique : la verification du medecin reste obligatoire.

POST /api/v1/scribe/jobs/{id}/reformulate accepte currentDraft et, facultativement, section. Il envoie transcription et brouillon courant au vrai client Groq en mode real, puis retourne current, proposed et baseVersion. Il ne sauvegarde rien. La comparaison affiche les deux versions ; Accepter ne modifie que le formulaire, puis Enregistrer le brouillon sauvegarde explicitement. Conserver ma version et Annuler ne modifient rien.

En reformulation partielle, les autres champs sont preserves exactement cote Java. Toute rubrique explicitement Non precise conserve sa valeur, meme si le fournisseur invente un ajout. Cette protection cible les informations absentes ; elle ne remplace pas la verification des autres faits reformules. Un document valide refuse l'appel : creer d'abord une revision distincte a revalider.

PUT draft accepte If-Match avec la version technique du job. Le frontend l'envoie pour refuser une sauvegarde concurrente obsolete. Les modifications locales restent presentes en cas de conflit/reseau. Le mode mock renvoie une proposition inchangee, clairement identifiee comme simulation.

## PDF

PDFBox 3.0.8, licence Apache 2.0 : https://pdfbox.apache.org/ et https://pdfbox.apache.org/download . Police Liberation Sans fournie dans les ressources de la dependance et embarquee dans le PDF, sans copier de police Windows dans Git.

GET /api/v1/scribe/jobs/{id}/pdf?download=false : application/pdf, Content-Disposition inline. download=true propose une piece jointe. Meme controle medecin/proprietaire et expiration que le brouillon. Aucun appel G4 n'est declenche.

Format A4 portrait, texte vectoriel, accents, retours a la ligne et decoupe des mots longs, marges, sauts de page, pagination, contexte patient/consultation/etablissement, medecin et dates francaises. Antecedents/allergies ne sont imprimes que s'ils sont renseignes. Aucune signature manuscrite, aucun cachet et aucune certification inventes.

Avant validation : BROUILLON - NON VALIDE. Apres : identite et date reelles du validateur. Le contenu provient uniquement du JSON sauvegarde, jamais des corrections locales non enregistrees. Le frontend bloque donc l'export lorsque des corrections sont en attente.

Le PDF est regenere a partir de la version clinique figee ; la date de generation peut varier. La reference de validation est stable, meme si le statut de publication change. Une revision utilise un nouvel UUID et n'altere pas l'ancien document. Le nom de fichier utilise l'UUID, sans nom patient ni INS. Cache-Control: no-store. Le navigateur utilise une URL Blob revoquee a la fermeture de la previsualisation. Les PDF restent exportables sans G4, tant que le contenu temporaire n'a pas expire.

## Execution apres mise a jour

Le processus reel deja lance sur 8015 ne peut pas charger les nouvelles classes sans redemarrage. L'interface detecte ses anciennes capacites et indique ce besoin, plutot que de laisser appeler des routes PDF/reformulation absentes.

Depuis PowerShell :

```powershell
& 'C:\Users\user\Desktop\smart-health\Smart-Health-Nation-Microservices\ms-medical-scribe\docs\start-local.ps1' -AiMode real
```

Utilisateur : Entree selectionne root pour XAMPP ; mot de passe vide : Entree ; saisir ensuite la cle Groq privee actuelle dans l'invite masquee. Ne pas recreer une cle a chaque lancement si la cle actuelle n'est pas exposee. Ne pas partager la cle dans le chat. Le lanceur redemarre seulement le backend Medical Scribe identifie. Attendre Started MedicalScribeApplication, laisser la console ouverte et recharger http://127.0.0.1:5173 (Ctrl+F5 si necessaire).

Si l'apercu n'est pas deja actif : .\docs\start-preview.ps1. Pour la verification reproductible : .\mvnw.cmd -B -ntp test et .\docs\test-frontend.ps1. GROQ_API_KEY reste uniquement dans l'environnement du backend, avec SCRIBE_AI_MODE=real et SPRING_PROFILES_ACTIVE=local pour la demonstration fictive. Voir README pour les autres limites/configurations.

## Resultats et limites de tests

- 50 tests backend reussis : 18 clients Groq sur serveur HTTP de test et 32 workflow/JPA/Flyway/securite/PDF.
- 19 tests React reussis : comparaison/acceptation/refus, PDF et corrections locales, plus 7 tests du hook dont rejet d'une duree zero.
- Chrome reel avec microphone simule : start, pause (compteur stable), resume, stop, WebM valide 33 801 octets, duree 2,519 s, lecture avancant a 0,663 s, puis reenregistrement reussi.
- Backend reel conserve sur 8015 : WAV francais synthetise par Windows Hortense, 897 768 octets, STT Groq reel TRANSCRIBED (249 caracteres), puis GPT-OSS reel DRAFT_READY. Session fictive 638a7a8a-575c-48f1-a8a3-389be10476b6.
- Ce test reel a utilise les adaptateurs du backend deja lance, avant son redemarrage : il ne constitue PAS une verification live du nouveau prompt a huit rubriques ni de la nouvelle reformulation. Leur logique est testee avec reponses fournisseur simulees. La reformulation Groq reelle reste a revalider apres redemarrage avec la cle privee ; elle n'a pas ete extraite du processus.
- Instance temporaire du meme module sur 8016 en mode mock : parcours HTTP avec XAMPP, proposition sans sauvegarde automatique, PDF brouillon/valide telechargeable, publication avant validation refusee 409, revision distincte. PDF valide de 14 636 octets. Cette instance est arretee apres QA.
- Chrome desktop 1440 px et tablette 820 px : huit champs, comparaison/refus, ouverture/fermeture de la previsualisation PDF et disposition tablette a une colonne sans debordement horizontal. Captures inspectees dans target.
- PDF brouillon et valide ouverts par PDFBox, texte extrait/verifie, documents longs multipages sans perte de la fin, rendus PNG inspectes. Exemples : target/pdf-draft-check.pdf et target/pdf-validated-check.pdf.

Le microphone physique de l'utilisateur n'est pas certifie par le microphone simule ; le WAV francais fournit un vrai contenu audio mais pas un test de sa voix. Les codes STT HTTP/tests ne garantissent pas l'absence d'hallucination clinique du modele. Les informations doivent etre relues avant validation.

G4 reste simule : contrat d'ecriture officiel absent. G1/controle d'etablissement reel et raccordement au vrai frontend commun restent dependants des contrats absents. Aucun autre microservice n'a ete modifie. Pas de commit/push.