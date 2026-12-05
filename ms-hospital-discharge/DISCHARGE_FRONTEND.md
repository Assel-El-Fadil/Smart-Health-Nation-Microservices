# Interface Smart Hospital Discharge

Le module est intégré au portail professionnel existant de P1/P2 dans `ms-health-data-exchange/p1-portal`, en HTML, CSS et JavaScript sans nouveau framework ni dépendance. `g1-portal-ui` est le portail G1 distinct. Le portail P1 ne disposait pas du layout latéral des maquettes ; la vue ajoute une sidebar et réutilise l'élément d'en-tête du portail avec un contenu adapté pendant l'affichage de la sortie. L'en-tête est remis à sa place au retour ; Patients et Partage reviennent aux fonctions existantes lorsque le portail est connecté.

## Fichiers et coordination P1

- `src/main/resources/static/discharge/discharge-api.js` : adaptateur HTTP et fixtures en mémoire.
- `src/main/resources/static/discharge/discharge-ui.js` : layout, liste, filtres, détail, sélection de séjour et bouton réutilisable.
- `src/main/resources/static/discharge/discharge.css` : styles préfixés `d-` et contenus dans `#discharge-root`.
- `src/test/discharge/` : tests Node et serveur d'aperçu statique local.

Deux fichiers communs ont été modifiés : `index.html` charge les trois fichiers, ajoute le bouton Sorties et le conteneur de la vue ; `app.js` transmet la session et le client `request`, ouvre la vue réservée aux médecins, restitue les liens existants, efface les données de simulation à la déconnexion et ajoute le code HTTP aux erreurs. Le paramètre `?dischargeMode=mock` active explicitement l'aperçu fictif avant toute requête d'authentification du portail. Ces changements sont les points à examiner avec P1 lors de la fusion.

## Démarrage et routes

Aperçu **statique fictif**, sans MySQL, backend ni authentification, avec Node.js :

```powershell
cd ms-health-data-exchange/p1-portal
node src/test/discharge/static-demo-server.js
```

Ouvrir `http://127.0.0.1:4173/?dischargeMode=mock#/doctor/discharges`. Un détail exemple est accessible sur `http://127.0.0.1:4173/?dischargeMode=mock#/doctor/discharges/1`. Les routes utilisent le fragment URL pour rester compatibles avec le serveur statique existant. L'aperçu n'ouvre pas de session réelle ; les autres modules et la déconnexion sont indisponibles. Les créations et identifiants sont fictifs, conservés en mémoire et perdus au rechargement. Ne pas utiliser de données réelles.

Sans `dischargeMode=mock`, le mode API est sélectionné : le portail conserve son authentification et le client HTTP commun appelle les chemins relatifs `/api/v1/discharge`. Aucun repli automatique vers les fixtures n'est effectué. L'exécution réelle exige une origine ou un proxy commun dirigeant ces chemins vers le Gateway/service, le service Discharge et sa base disponibles, et un JWT G1 valide avec les claims attendus. Le login fictif propre à P1 ne constitue pas un JWT G1 compatible avec Discharge. Le routage et l'authentification communs restent à coordonner ; ils ne sont pas modifiés ici. Le sélecteur réel des séjours n'est pas encore disponible et n'est pas remplacé par des données fictives en mode API.

L'endpoint existant `POST /api/v1/discharge` est complété par `GET /api/v1/discharge/my?page=0&size=20`, `GET /api/v1/discharge/{id}` et `GET /api/v1/discharge/{id}/context`. La liste est limitée à 100 éléments par page, au médecin et à son établissement ; son affichage actuel lit la première page uniquement. Les détails requièrent le même médecin et établissement. Le contexte est vérifié avant lecture G4 puis vérifié à nouveau face au séjour retourné. Les informations cliniques détaillées ne sont pas demandées. Les règles de délégation et les contrats G1/G4 restent provisoires. La liste ne fournit pas encore les étapes ou noms patients ; en mode API progression et noms sont indiqués comme indisponibles tant qu'ils ne sont pas fournis par une source autorisée. Les critères de blocage réels ne sont pas encore définis.

## Intégration par P1

Le composant DOM réutilisable `window.G5Discharge.createPrepareButton(encounterId, context)` retourne un élément à insérer dans la page P1. `context` doit être le même contexte de portail transmis à `open` : `{user, hospitalId, hospitalName, request, logout, openPatients, openExchange}`. Le bouton transmet uniquement l'identifiant du séjour, désactive les clics pendant la requête et affiche les erreurs ; il ouvre le détail après succès. P1 décidera où le monter après coordination ; aucune de ses pages patient n'a été modifiée ici.

## Vérification

```powershell
cd ms-health-data-exchange/p1-portal
node --check src/main/resources/static/discharge/discharge-api.js
node --check src/main/resources/static/discharge/discharge-ui.js
node --test src/test/discharge/discharge-api.test.js
# Dans un autre terminal, laisser tourner le serveur statique ci-dessus :
node --test src/test/discharge/discharge-browser.test.js
```

Le test navigateur utilise Chrome à son emplacement Windows habituel ; `CHROME_PATH` permet de choisir un autre exécutable. Il teste le mode fictif sans appeler `/api/`. Les tests backend isolés n'utilisent pas MySQL et ne valident ni les droits G1 réels ni les requêtes SQL. Les formulaires médicaux, la checklist et la validation, la recherche clinique réelle, l'enrichissement massif, les filtres avancés et la pagination visuelle restent reportés.
