# PDF médical institutionnel — 5 décembre 2026

Le générateur existant PdfReportService utilise toujours PDFBox et les brouillons autorisés sauvegardés. Aucun autre microservice ni schéma de base n'a été modifié.

## Présentation

A4 portrait, titres bleu nuit, filet turquoise, neuf rubriques ordonnées, données patient/consultation sur deux colonnes, pagination et rappel du statut en pied de page. Le format SOAP existant est conservé si cette présentation a été choisie.

Les mentions automatiques de démonstration et de génération IA, le nom du module, la date technique de génération et les références dérivées du job sont retirés du document. Les métadonnées PDF se limitent à Title, Creator (Maroc Smart Health Nation) et Subject. L'UUID n'est plus dans les métadonnées, le nom du fichier serveur ou le nom du téléchargement frontend.

Les suffixes de présentation « (fictif) » des identités sont retirés. Les identifiants de démonstration ne sont pas transformés en nouveaux identifiants plausibles : ils sont remplacés dans la présentation par « Non renseigné ». Un établissement de démonstration n'est pas présenté comme un véritable établissement configuré. Aucune donnée n'est modifiée dans le backend.

Les paragraphes cliniques saisis/corrigés par le médecin sont conservés. Il n'y a volontairement pas de remplacement global de mots dans ces paragraphes : si le médecin écrit lui-même « contexte fictif », ce contenu reste présent. Cela respecte l'exigence de conserver exactement les modifications médicales, tout en supprimant les mentions automatiques de processus.

## Identités et statuts

BROUILLON — NON VALIDÉ tant que date et identité de validation ne sont pas toutes deux disponibles. COMPTE RENDU VALIDÉ après validation enregistrée. Le contrôleur conserve les contrôles d'accès déjà existants.

Le contrat actuel fournit un identifiant validateur, pas son nom professionnel. L'identifiant n'est plus affiché comme s'il était un nom. Le backend peut résoudre un nom depuis la configuration institutionnelle professional-names ; en son absence : « Non renseigné ». Aucun nom de médecin n'a été ajouté à la configuration de ce poste.

Aucune référence documentaire officielle G4 n'est fournie par le contrat actuel : « Référence du document : Non renseigné », sans création d'un faux identifiant. Aucune signature, aucun cachet ou numéro professionnel inventé. Aucun message de publication G4.

La date de consultation et les dates documentaires/validation proviennent de Spring Boot ; pas de date de validation calculée dans le navigateur.

## Logo et établissement

Aucun fichier image/logo n'a été trouvé dans le dépôt, même parmi les fichiers ignorés hors dépendances et target. Le chemin du logo officiel a été demandé à l'utilisateur. La prise en charge est implémentée et testée, mais le logo officiel ne peut pas être intégré tant que le fichier n'est pas disponible.

Configuration serveur disponible :

```yaml
scribe:
  pdf:
    logo-path: ${SCRIBE_PDF_LOGO_PATH:}
    establishment: ${SCRIBE_PDF_ESTABLISHMENT:}
    medical-service: ${SCRIBE_PDF_MEDICAL_SERVICE:}
    # À alimenter uniquement depuis les identités professionnelles autorisées :
    # professional-names:
    #   "<identifiant-validateur-enregistré>": "<nom-professionnel-vérifié>"
```

Le logo accepte une ressource classpath: ou file: pointant vers une image PNG/JPEG autorisée, limitée à 5 Mo. Exemple de syntaxe de chemin : file:C:/chemin/logo-officiel.png. Il conserve ses proportions, en haut à gauche, sur toutes les pages. Sans logo configuré, seul le nom du projet apparaît ; aucun logo alternatif n'est inventé. Une image configurée mais illisible provoque une erreur d'export au lieu d'une confirmation incorrecte.

Les noms du dictionnaire sont des informations administrées côté serveur ; ce n'est pas une preuve d'identité G1. Il faut les alimenter depuis une source institutionnelle vérifiée. L'intégration G1 reste hors du périmètre du générateur PDF.

## Vérifications exécutées

- Suite backend complète : 71 tests réussis. Après ajustement de l'espacement, les 41 tests concernés PDF/workflow ont été relancés : tous réussis.
- Frontend : 36 tests réussis, dont prévisualisation PDF et absence de publication implicite ; bundle de la même interface reconstruit.
- Contenu et métadonnées : absence des mentions automatiques, modèles et UUID ; neuf rubriques, accents et constantes conservés.
- Statuts : brouillon sans identité de validation affichée ; validé avec nom issu de la configuration de test, ou « Non renseigné » sans nom disponible.
- Logo : image de test synthétique incorporée en XObject PDF ; aucune image de test n'a été installée comme logo de production.
- Longs documents : pagination et dernière ligne présentes ; formats consultation et SOAP testés.
- Aperçu inline et téléchargement attachment : application/pdf, Cache-Control no-store, nom sans UUID.
- Avant/après export : réponse du job strictement identique, historique inchangé, aucun appel G4.
- Aperçu visuel inspecté : target/pdf-institutional-draft.png. Le rapport court de référence tient sur une page ; pas de conclusion isolée sur une deuxième page.

Exemple à ouvrir : target/pdf-institutional-draft.pdf. Il s'agit d'un artefact de test produit depuis des données synthétiques et non d'un compte rendu validé.

## Activation

Le code PDF modifié doit être chargé par un redémarrage du backend existant :

```powershell
.\docs\start-local.ps1 -AiMode real
```

Puis recharger l'interface et utiliser Prévisualiser le PDF ou Télécharger le PDF sur la version enregistrée sélectionnée. Aucun export ne publie dans G4. Le serveur actif n'a pas été arrêté pour extraire ou réutiliser une clé depuis le chat.

## Fichiers modifiés

- src/main/java/com/g5/scribe/service/PdfReportService.java
- src/main/java/com/g5/scribe/config/PdfProperties.java (nouveau)
- src/main/java/com/g5/scribe/controller/PdfReportController.java
- src/main/resources/application.yml
- frontend-integration/MedicalScribe.jsx (nom du téléchargement uniquement)
- src/test/java/com/g5/scribe/PdfReportServiceTest.java (nouveau)
- src/test/java/com/g5/scribe/MedicalScribeWorkflowTest.java
- docs/pdf-institutionnel.md et lien du README

Aucun commit ni push.