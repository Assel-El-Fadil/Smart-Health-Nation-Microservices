# ms-facturation-amo (Groupe 1)

## Rôle
Gère le cycle de vie de la **Feuille de Soins Électronique (FSE)** selon les règles officielles CNSS / CNOPS :
* Vérification du délai légal de 60 jours et des droits ouverts (via `ms-identite-ins`).
* Codage des actes (**NGAP**, **INPE** praticien) et application du **Tarif National de Référence (TNR)**.
* Calcul automatique de la part AMO (70 % soins courants, 90 % hospitalisation, 100 % ALD) et du reste à charge.
* Transmission de la FSE calculée à `ms-ia-fraude` avant liquidation.

## Endpoints Exposés
* `GET /health` : État du service
* `POST /api/v1/fse/liquidate` : Liquide une FSE et déclenche le contrôle IA (voir `doc/payloads/g1-ms-facturation-amo.json`).

## Statut LOT 2

Socle (tâche 6) en place ; **la dispensation pharmacie n'est pas encore implémentée** (tâche 8).

* `GET /health` : public, renvoie uniquement `{"status":"UP"}` (aucune donnée personnelle).
* `POST /api/v1/fse/pharmacy` : réservé à `PHARMACIEN` / `AGENT_AMO` — **à implémenter (tâche 8)**.

Le socle `/fse/**` est partagé avec le Membre 1 (`/fse/consultation`, authentifié sans
restriction de rôle) et le Membre 6 (liquidation) : ne pas durcir les matchers génériques.

Construction et exécution locales :

```powershell
./mvnw.cmd clean verify
docker compose up -d
SPRING_PROFILES_ACTIVE=dev ./mvnw.cmd spring-boot:run   # PowerShell : $env:SPRING_PROFILES_ACTIVE="dev"
```
