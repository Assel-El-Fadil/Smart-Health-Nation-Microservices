# Modèle fourni et qualité de reformulation — 5 décembre 2026

## PDF

Le générateur existant reprend la structure visuelle de la référence fournie dans le chat : logo prévu à gauche, séparation verticale, titre de projet à droite, informations institutionnelles, filet turquoise, titre centré, encadré patient arrondi, numéros de rubriques dans des badges, bandeaux de titres turquoise pâle et statut centré en pied de page. L'exemple court tient sur une page et a été inspecté visuellement. Les rapports longs restent paginés.

Aucune valeur médicale de l'image modèle n'est copiée dans un rapport patient. L'âge structuré n'existe pas dans le contrat actuel : il reste « Non renseigné », sans extraction approximative depuis un paragraphe. Établissement, service et identité professionnelle utilisent les données/configurations autorisées ; aucune information n'a été inventée pour remplir le modèle.

L'image du logo est visible dans le message mais n'est pas exposée comme fichier dans les pièces jointes locales accessibles. Le chemin a été demandé à l'utilisateur. Le fichier Downloads/LOGO.jpg et l'image du PDF Downloads/compte_rendu.pdf ont été vérifiés : ils correspondent à un logo universitaire différent, donc n'ont pas été intégrés.

L'emplacement prêt à recevoir l'image PNG originale est :

src/main/resources/branding/logo-maroc-smart-health-nation.png

Le logo sera chargé automatiquement au démarrage lorsqu'il sera présent. La surcharge SCRIBE_PDF_LOGO_PATH reste possible (ressource classpath: ou file:). Aucun logo approximatif ou généré n'a été créé. En l'absence du fichier, l'aperçu fourni reste sans logo.

Exemple produit : target/pdf-institutional-draft.pdf. Audit, données et traces backend conservés ; métadonnées de processus exclues de l'export. Les paragraphes corrigés par le médecin restent intacts.

## Causes de qualité identifiées et corrections

L'ancien appel pour une rubrique demandait encore un JSON de neuf champs ; il recevait aussi la transcription précédente, ce qui pouvait réintroduire du texte antérieur aux corrections. La génération initiale et la reformulation utilisaient un même ensemble de consignes, alors que leurs objectifs diffèrent.

La reformulation utilise désormais :

- Un prompt éditorial dédié avec exemples de réécriture fidèle, consignes pour chaque amélioration choisie et vérification avant réponse.
- Le brouillon courant comme seule source. La transcription ancienne n'est plus transmise lors d'une reformulation.
- Un seul champ de sortie pour une rubrique ; neuf champs pour le rapport complet. Les champs hors portée sont refusés et le brouillon original est fusionné côté serveur.
- Un seul appel fournisseur, sans second appel systématique de révision.
- Conservation des rubriques explicitement non renseignées. Une rubrique entièrement absente revient inchangée sans appel inutile.
- Contrôles mécaniques sur les valeurs numériques, certaines unités/durées, la perte globale de marqueurs négatifs/incertains dans chaque rubrique et le statut allergique non vérifié. Une proposition suspecte est rejetée avec AI_REWRITE_FIDELITY ; le texte enregistré n'est pas modifié.
- Message explicite lorsque la proposition ne change rien et bouton d'application désactivé pour ce cas.

Ces contrôles ne sont pas une validation sémantique clinique complète : ils ne détectent pas toutes les altérations de sens, de relation, de médicament ou de négation. Ils peuvent refuser une paraphrase correcte si elle exprime les chiffres/unités ou réserves d'une façon non reconnue. Aucune garantie d'IA infaillible ou de performance médicale n'est annoncée. La comparaison et la validation humaine sont maintenues.

Le modèle déjà utilisé est openai/gpt-oss-120b. Aucun changement commercial de modèle n'est présenté comme une correction magique. reasoning_effort medium est explicite pour GPT-OSS ; il correspond au mode par défaut documenté. Le schéma JSON garantit la forme attendue, pas la véracité des faits. Une réduction du temps ou du coût n'a pas été mesurée en réel pendant cette livraison ; la sortie partielle demande un champ au lieu de neuf.

Références techniques vérifiées : https://console.groq.com/docs/api-reference et https://console.groq.com/docs/structured-outputs.

## Tests et preuves

- Suite backend complète après correction initiale : 77 tests réussis. Contrôle des unités ajouté ensuite : 33 tests clients Groq réussis (au lieu de 32), dont refus d'un changement de 3 jours en 3 mois. Les trois tests PDF ont été relancés après configuration de l'emplacement automatique du logo : réussite. Total des tests backend présents : 78.
- Frontend : 37 tests réussis, incluant l'affichage honnête d'une proposition identique et l'impossibilité de l'appliquer.
- Test d'une valeur changée 38,1 → 38,2 : proposition refusée ; texte source inchangé.
- Tests de perte de négation, d'hypothèse et de statut allergique non vérifié : refus.
- Test de paraphrase fidèle avec 38,1 / 38.1, absence de dyspnée et hypothèse virale : accepté.
- Test du schéma d'une rubrique : un seul champ, aucune ancienne transcription envoyée, aucune donnée patient ajoutée.
- Nouveau PDF rendu et inspecté visuellement ; modèle court sur une page ; logo testé avec une image synthétique de test, pas installé comme logo officiel.
- Interface reconstruite à partir du composant existant. Aucun deuxième frontend.

Les tests du nouveau client utilisent un fournisseur HTTP local contrôlé. Le serveur actif annonce bien le mode real et GPT-OSS 120B, mais sa JVM doit être redémarrée pour charger ces nouvelles classes. Une nouvelle mesure réelle des corrections ne peut pas être revendiquée avant ce chargement ou l'exécution du diagnostic ci-dessous.

## Mesure réelle reproductible

Un diagnostic indépendant de MySQL et du serveur est disponible :

```powershell
.\docs\test-ai-quality.ps1
```

Il utilise la clé déjà valide dans une invite masquée, compile le client effectivement modifié puis appelle Groq sur deux textes de test intégralement fictifs. Il affiche les lignes QUALITY_ avec résultat mécanique, présence d'un changement et durée mesurée ; il écrit les versions comparées dans target/ai-quality-real.json. Il ne modifie aucune session, ne valide aucun document et ne publie pas dans G4. Ne partager que les lignes QUALITY_, jamais la clé.

Le diagnostic Java a été compilé et le chemin sans clé vérifié : QUALITY_KEY_REQUIRED, aucun appel réseau effectué. Le diagnostic réel avec clé n'a pas été exécuté par l'agent : aucun secret n'a été extrait de la JVM ni repris du chat.

Pour charger le nouveau PDF et les corrections dans l'application :

```powershell
.\docs\start-local.ps1 -AiMode real
```

Puis Ctrl+F5 sur http://127.0.0.1:5173.

## Fichiers concernés

- src/main/java/com/g5/scribe/service/PdfReportService.java
- src/main/java/com/g5/scribe/config/PdfProperties.java
- src/main/resources/application.yml
- src/main/resources/branding/README.txt
- src/main/java/com/g5/scribe/client/real/GroqClinicalStructuringClient.java
- src/main/java/com/g5/scribe/client/real/RewriteFidelity.java
- frontend-integration/ReformulationPanel.jsx
- src/test/java/com/g5/scribe/GroqClientsTest.java
- src/test/java/com/g5/scribe/PdfReportServiceTest.java
- frontend-integration/tests/MedicalScribe.test.jsx
- docs/AiQualityCheck.java et docs/test-ai-quality.ps1
- docs/modele-et-qualite-ia.md et liens du README

Aucun commit ni push. Aucun autre microservice modifié.