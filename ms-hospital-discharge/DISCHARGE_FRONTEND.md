# Interface Smart Hospital Discharge

Le module est intégré au portail professionnel existant de P1/P2 dans `ms-health-data-exchange/p1-portal`, en HTML, CSS et JavaScript sans nouveau framework ni dépendance. Il utilise la même barre latérale et le même en-tête que les dossiers patients, le partage et Medical Scribe ; ses formulaires conservent leurs contrôles propres. Le changement de module préserve les états des vues et demande confirmation en présence de modifications non enregistrées. L'unification de la réception G1/P4 reste à réaliser.

## Fichiers et coordination P1

- `src/main/resources/static/discharge/discharge-api.js` : adaptateur HTTP et fixtures en mémoire.
- `src/main/resources/static/discharge/discharge-ui.js` : layout, liste, filtres, détail, sélection de séjour et bouton réutilisable.
- `src/main/resources/static/discharge/discharge.css` : styles préfixés `d-` et contenus dans `#discharge-root`.
- `src/test/discharge/` : tests Node et serveur d'aperçu statique local.

Les fichiers communs `index.html` et `app.js` intègrent la navigation et transmettent le contexte du portail. L'aperçu P3 exige une origine loopback et soit le serveur statique de démonstration, soit le portail Spring en mode d'authentification local. Ces changements sont à coordonner avec P1.

## Démarrage et routes

Pour le parcours P3 local sans portail Spring, démarrer le backend H2 avec le profil `local`, puis dans un second terminal :

```powershell
cd ms-health-data-exchange/p1-portal
node src/test/discharge/static-demo-server.js
```

Ouvrir `http://127.0.0.1:4173/?dischargeMode=local`. Le serveur est lié à `127.0.0.1` et fournit uniquement les fichiers et un indicateur d'aperçu. Le navigateur appelle réellement `http://localhost:8014/api/v1/discharge/**` avec le rôle et l'établissement locaux ; l'identité `TEST-INPE-001` est fournie et autorisée uniquement par le filtre du profil local du backend. Aucun service G1 ni MySQL n'est nécessaire. Le serveur statique ne fournit pas l'authentification P1/P2.

Sur le portail local, `?dischargeMode=mock#/doctor/discharges` conserve l'aperçu fictif en mémoire ; `?dischargeMode=local` utilise le backend Discharge sous son propre profil `local`. Ces modes ne constituent pas une session réelle. Ne pas utiliser de données réelles.

Sans `dischargeMode=mock`, le mode API utilise les chemins relatifs `/api/v1/discharge`. Le portail relaie ces appels vers le backend configuré par `DISCHARGE_BASE_URL` et transmet le JWT G1 du médecin, que le backend vérifie à nouveau. Aucun repli automatique vers les fixtures n'est effectué. Le login fictif P1 ne constitue pas un JWT G1 compatible avec Discharge : pour le parcours H2 fictif, utiliser `dischargeMode=local`. Le sélecteur réel des séjours n'est pas encore disponible et n'est pas remplacé par des données fictives en mode API.

La liste utilise `/api/v1/discharge/my/tracking` : recherche, filtres, statistiques et pagination sont calculés côté backend pour le médecin et son établissement. Les noms et services dépendent du DPI ; le détail utilise la checklist et les métadonnées administratives. Voir [API_REFERENCE.md](API_REFERENCE.md) pour les routes et limites. Les délégations et contrats G1/G4 restent à confirmer.

## Intégration par P1

Le composant DOM réutilisable `window.G5Discharge.createPrepareButton(encounterId, context)` retourne un élément à insérer dans la page P1. `context` doit être le même contexte de portail transmis à `open` : `{user, hospitalId, hospitalName, request, logout, openPatients, openExchange}`. Le bouton transmet uniquement l'identifiant du séjour, désactive les clics pendant la requête et affiche les erreurs ; il ouvre le détail après succès. P1 décidera où le monter après coordination ; aucune de ses pages patient n'a été modifiée ici.

## Vérification

L'aperçu statique seul ne fournit ni backend ni données médicales ; `dischargeMode=local` nécessite le backend H2 local. Les tests isolés ne valident ni les droits G1 réels ni les requêtes MySQL. Les contrats DPI et la publication clinique réelle restent à confirmer.
