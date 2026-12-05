# Correctif export PDF et simplification de la dictée

Cause reproduite : U+2011 (tiret insécable), présent dans trois des sept brouillons de test récents autorisés, est absent de la police PDF embarquée. La mesure de largeur et l'écriture du texte pouvaient toutes deux échouer.

Le générateur normalise désormais ce tiret en tiret standard pour le rendu uniquement. La normalisation Unicode NFC traite également les accents décomposés ; les caractères invisibles de séparation U+200B/U+2060/U+FEFF n'entrent pas dans l'encodage des glyphes. La mesure et l'écriture utilisent la même normalisation, sans modification du brouillon sauvegardé, des chiffres, des données d'audit ou des validations. Ce correctif ne prétend pas fournir une couverture universelle de toutes les écritures et de tous les emoji.

Les badges du header « IA réelle / IA simulée » et « Démonstration · données fictives » sont supprimés. Les deux cases permanentes d'autorisation/test et la case répétée dans l'éditeur sont supprimées. Les boutons ne dépendent plus de ces états disparus. Une confirmation unique au premier démarrage de la session assure que les dates d'autorisation et de confirmation ne sont pas inventées. L'annulation ne démarre pas le micro et ne poste aucune confirmation. Les permissions microphone du navigateur, la validation médicale et les protections backend restent actives.

Vérifications exécutées :

- 42 tests backend concernés réussis : 38 workflow et 4 PDF.
- 38 tests frontend réussis ; reconstruction du frontend existant effectuée.
- Les sept brouillons de test sauvegardés récents ont été rendus avec le nouveau générateur. Les trois contenant le tiret auparavant bloquant s'exportent correctement. Aucun contenu clinique n'a été affiché dans les journaux, aucune modification des jobs et aucun appel fournisseur.
- Exemple du correctif : target/pdf-unicode-fixed.pdf.

Fichiers modifiés : PdfReportService.java, MedicalScribe.jsx, RecorderPanel.jsx, PdfReportServiceTest.java, tests/MedicalScribe.test.jsx et cette note. Aucun autre microservice, aucune migration, aucun commit/push.

Le frontend reconstruit est disponible après Ctrl+F5. Le backend doit être redémarré pour charger la correction PDF : .\docs\start-local.ps1 -AiMode real, puis attendre Started MedicalScribeApplication. Le serveur actif n'a pas été arrêté pour extraire ou récupérer un secret.