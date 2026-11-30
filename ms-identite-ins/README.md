# ms-identite-ins

Identity service of the Smart Health Nation platform. At this stage it is **only the OAuth2 / OpenID Connect authorization server infrastructure**, built on Spring Authorization Server. The account domain (users, roles, registration) will be added later.

## 1. Purpose

**What it does**
- Issues **RS256-signed JWT access tokens** (`client_credentials` today; `authorization_code` with PKCE plus `refresh_token` are configured for the dev client).
- Publishes its **JWK Set** (`/oauth2/jwks`) and **OIDC discovery** (`/.well-known/openid-configuration`).
- Sets `iss` to the configured issuer and `aud` to `platform-api` on every access token.
- Persists registered clients, authorizations and consents in **MySQL** through the JDBC services, and **HTTP sessions** through Spring Session JDBC, so replicas can share state.
- Manages its schema with **Flyway** only (`ddl-auto: validate`).
- Registers with Eureka as `MS-IDENTITE-INS`.
- Manages **user accounts** for every role except PATIENT (`/api/v1/ins/comptes/**`), with **login** by e-mail + password and tokens carrying `roles`, `uid`, `email`, `etablissements`, `etablissement_actif` (see [11](#11-accounts-login-and-token-claims)).
- Returns **one uniform JSON format for every error** (see [12](#12-error-format)).

**What it deliberately does not do (yet)**
- **No patient login yet:** patients are identified by the INS (LOT 3 MPI) and have no account in `users`; the `ins` token claim is a TODO.
- It doesn't route traffic or protect other services. The gateway and each business service validate tokens themselves.

## 2. Place in the architecture

```
client ──► api-gateway :8080 ──lb://ms-identite-ins──► ms-identite-ins :8001 ──► MySQL (identity_db)
              │  validates JWT with keys from          │   Flyway, OAuth2 tables, SPRING_SESSION
              └──── GET http://localhost:8001/oauth2/jwks (direct)
                                                       │ register / heartbeat
                                                       ▼
                                              service-registry :8761
```

The issuer is fixed by configuration (`IDENTITY_ISSUER`, default `http://localhost:8001`), so tokens have the same `iss` whether they were requested directly or through the gateway. The gateway sends `X-Forwarded-*` headers, so browser redirects (for example to `/login`) point at the gateway.

**Security filter chains (in order)**
1. **Authorization server** ([`AuthorizationServerConfig`](src/main/java/com/g1/msidentiteins/security/AuthorizationServerConfig.java)): SAS endpoints with OIDC. Unauthenticated HTML requests are redirected to `/login`. Bearer tokens are accepted for `/userinfo`.
2. **Resource server for `/api/**`** ([`ResourceServerConfig`](src/main/java/com/g1/msidentiteins/security/ResourceServerConfig.java)): JWT required (issuer and audience checked, as on the gateway). Stateless, CSRF disabled.
3. **Default** ([`DefaultSecurityConfig`](src/main/java/com/g1/msidentiteins/security/DefaultSecurityConfig.java)): form login for the browser authorization-code flow. `/actuator/health`, `/actuator/info` and `/error` are public.

## 3. Tech stack and key dependencies

| | |
|---|---|
| Java / Boot / Cloud | 21 / Spring Boot 3.5.16 / Spring Cloud 2025.0.3 |
| Auth | Spring Authorization Server 1.5.8 (`spring-boot-starter-oauth2-authorization-server`), `spring-boot-starter-oauth2-resource-server`, `spring-boot-starter-security` |
| Persistence | MySQL 8 (`mysql-connector-j`), `spring-boot-starter-data-jpa`, `flyway-core` + `flyway-mysql`, `spring-session-jdbc` |
| Other | `spring-boot-starter-web`, `spring-boot-starter-validation`, `spring-cloud-starter-netflix-eureka-client`, `spring-boot-starter-actuator` |
| Test | `spring-boot-starter-test`, `spring-security-test`, `spring-boot-testcontainers`, Testcontainers `mysql` + `junit-jupiter` |

Package layout:

| Package | Contents |
|---|---|
| `config` | `IdentityProperties` (`identity.*`) |
| `security` | the three filter chains, `JwtConfig` (JWKSource + decoder), `SigningKeys`, `AccessTokenCustomizer`, `TokenClaims`, `AccountUserDetailsService` (login), `MethodSecurityConfig`, `PasswordEncoder` |
| `dev` | dev-profile client seeder |
| `web` | smoke-test controller |

## 4. Configuration

[`application.yml`](src/main/resources/application.yml) holds the shared settings. [`application-dev.yml`](src/main/resources/application-dev.yml) holds dev-only settings: the ephemeral key fallback and the seeded client.

| Environment variable | Default | Description |
|---|---|---|
| `SERVER_PORT` | `8001` | HTTP port. |
| `SPRING_PROFILES_ACTIVE` | *(none)* | `dev` = ephemeral signing key if none configured, plus the seeded dev client. |
| `DB_URL` | `jdbc:mysql://localhost:3306/identity_db?preserveInstants=true&connectionTimeZone=UTC&forceConnectionTimeZoneToSession=true` | JDBC URL. **Keep the time-zone parameters**; Spring Authorization Server needs them on MySQL to store instants correctly. |
| `DB_USERNAME` | `identity` | DB user (local-dev default only). |
| `DB_PASSWORD` | `identity` | DB password (local-dev default only). |
| `IDENTITY_ISSUER` | `http://localhost:8001` | Token `iss` and discovery issuer. Must equal what the gateway and services validate. |
| `JWT_AUDIENCE` | `platform-api` | `aud` of access tokens. |
| `JWT_KEYSTORE_PATH` | *(empty)* | PKCS12 keystore with the RSA signing key, e.g. `file:/run/secrets/identity-signing.p12`. **Required outside `dev`.** Startup fails without it. |
| `JWT_KEYSTORE_PASSWORD` | *(empty)* | Keystore and key password (required when a path is set). |
| `JWT_KEY_ALIAS` | *(empty)* | Key entry alias. Empty means the keystore's single key entry. |
| `JWT_KEY_ID` | *(empty)* | `kid` in the JWKS and token headers. Empty means the RFC 7638 thumbprint (stable for a given key). |
| `EUREKA_URL` | `http://localhost:8761/eureka/` | Eureka server(s). |
| `FORWARD_HEADERS_STRATEGY` | `native` | How `X-Forwarded-*` headers are honoured. With `native`, Tomcat trusts them only from private-range or loopback proxies. |
| `SUPER_ADMIN_EMAIL` / `SUPER_ADMIN_PASSWORD` | *(unset)*; dev: `superadmin@smart-health.local` / `superadmin-dev-secret` | First platform administrator, created at startup when no active `SUPER_ADMIN` exists (section 11). Set both or neither; password min. 8 characters, never logged. |
| `SUPER_ADMIN_NOM` / `SUPER_ADMIN_PRENOM` | `Administrateur` / `Plateforme` | Name of that account. |
| **dev profile only** | | |
| `DEV_CLIENT_ID` | `platform-dev-client` | Seeded client ID. |
| `DEV_CLIENT_SECRET` | `dev-secret` | Seeded client secret (stored `{bcrypt}`-encoded; local-dev default only). |
| `DEV_CLIENT_REDIRECT_URI` | `http://localhost:3000/callback` | Redirect URI for `authorization_code`. |
| `DEV_CLIENT_ACCESS_TOKEN_TTL` | `15m` | Access-token lifetime. |
| `DEV_BACKOFFICE_CLIENT_ID` | `platform-backoffice` | Seeded back-office client (`client_credentials`, scope `comptes.gestion`). |
| `DEV_BACKOFFICE_CLIENT_SECRET` | `backoffice-secret` | Its secret (local-dev default only). |
| `DEV_BACKOFFICE_CLIENT_ACCESS_TOKEN_TTL` | `15m` | Its access-token lifetime. |
| **docker-compose.yml** | | |
| `MYSQL_DATABASE` / `MYSQL_ROOT_PASSWORD` / `MYSQL_HOST_PORT` | `identity_db` / `root-dev-only` / `3306` | Local MySQL container. It also uses `DB_USERNAME` and `DB_PASSWORD`. |
| **integration test** | | |
| `IT_DB_URL` / `IT_DB_USERNAME` / `IT_DB_PASSWORD` | *(unset)* | Run the integration test against an existing MySQL instead of Testcontainers. |

Other fixed settings:
- Spring Session JDBC uses `initialize-schema: never` (Flyway creates the tables) and `cleanup-cron: "0 * * * * *"`. The session store needs no `store-type` property; that property was removed in Spring Boot 3.0 and the JDBC store is detected automatically.
- Actuator exposes only `health` and `info`, with details `when_authorized`.
- The Eureka instance ID is `ms-identite-ins:<ip>:<port>`, with `prefer-ip-address: true`.

## 5. Running locally

Prerequisites: JDK 21, plus Docker (for the bundled MySQL) **or** an existing MySQL 8. Start order: **service-registry → ms-identite-ins → api-gateway**.

```bash
cd ms-identite-ins

# 1. Database
docker compose up -d                      # MySQL 8.4, db identity_db, user identity/identity
#    port 3306 already taken? ->  MYSQL_HOST_PORT=3307 docker compose up -d
#    and DB_URL='jdbc:mysql://localhost:3307/identity_db?preserveInstants=true&connectionTimeZone=UTC&forceConnectionTimeZoneToSession=true'
#    Existing MySQL instead of Docker:
#      CREATE DATABASE identity_db;
#      CREATE USER 'identity'@'localhost' IDENTIFIED BY 'identity';
#      GRANT ALL ON identity_db.* TO 'identity'@'localhost';

# 2. Start with the dev profile (ephemeral key + seeded client)
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev     # Windows: mvnw.cmd ...
# or
./mvnw clean package && SPRING_PROFILES_ACTIVE=dev java -jar target/ms-identite-ins-0.0.1-SNAPSHOT.jar
```

Flyway applies `V1` and `V2` on first start. The log then shows a WARN about the **ephemeral** signing key and `Seeded dev OAuth2 client 'platform-dev-client'`.

Running **without** `dev` requires a real key:

```bash
keytool -genkeypair -alias identity-signing -keyalg RSA -keysize 3072 -storetype PKCS12 \
  -keystore identity-signing.p12 -dname "CN=ms-identite-ins" -validity 825
JWT_KEYSTORE_PATH=file:./identity-signing.p12 JWT_KEYSTORE_PASSWORD=... JWT_KEY_ID=identity-2026-01 \
  java -jar target/ms-identite-ins-0.0.1-SNAPSHOT.jar
```

## 6. Endpoints

All of these are also reachable through the gateway (`http://localhost:8080/...`), except the actuator endpoints.

| URL | Purpose |
|---|---|
| `POST /oauth2/token` | Token endpoint (`client_secret_basic`) |
| `GET /oauth2/authorize` | Authorization endpoint (authorization code + PKCE) |
| `GET /oauth2/jwks` | JWK Set (public key only, with `kid`) |
| `GET /.well-known/openid-configuration`, `/.well-known/oauth-authorization-server` | Discovery metadata |
| `POST /oauth2/introspect`, `POST /oauth2/revoke` | Introspection and revocation (client authentication required) |
| `GET /userinfo`, `/connect/logout` | OIDC UserInfo and RP-initiated logout (not routed through the gateway yet) |
| `GET /login`, `POST /logout` | Form login and logout pages |
| `GET /api/v1/ins/ping` | **Smoke-test endpoint (temporary):** returns `{"status":"ok","subject":…,"audience":…}` for a valid JWT. It exists only to prove end-to-end token validation and can be deleted once real endpoints exist ([`PingController`](src/main/java/com/g1/msidentiteins/web/PingController.java)). |
| `GET /actuator/health` (+ `/liveness`, `/readiness`), `/actuator/info` | Probes |

## 7. Verifying it works

```bash
# Token (directly; use :8080 to go through the gateway)
curl -s -u platform-dev-client:dev-secret -d grant_type=client_credentials http://localhost:8001/oauth2/token
# {"access_token":"eyJ...","token_type":"Bearer","expires_in":900}

TOKEN=$(curl -s -u platform-dev-client:dev-secret -d grant_type=client_credentials \
  http://localhost:8001/oauth2/token | python -c "import sys,json; print(json.load(sys.stdin)['access_token'])")

# Decode the claims: iss = http://localhost:8001, aud = platform-api, sub = platform-dev-client
echo "$TOKEN" | cut -d. -f2 | python -c "import sys,base64,json; s=sys.stdin.read().strip(); print(json.loads(base64.urlsafe_b64decode(s+'='*(-len(s)%4))))"

curl -s http://localhost:8001/oauth2/jwks                                # {"keys":[{"kty":"RSA","kid":"...",...}]}
curl -s http://localhost:8001/.well-known/openid-configuration           # "issuer":"http://localhost:8001"

curl -i http://localhost:8001/api/v1/ins/ping                          # 401, WWW-Authenticate: Bearer
curl -i -H "Authorization: Bearer $TOKEN" http://localhost:8001/api/v1/ins/ping
# 200 {"status":"ok","subject":"platform-dev-client","audience":["platform-api"]}

curl -s -o /dev/null -w "%{http_code}\n" -u platform-dev-client:wrong -d grant_type=client_credentials \
  http://localhost:8001/oauth2/token                                     # 401
```

A single-element `aud` is serialized as a string (`"aud":"platform-api"`). RFC 7519 allows this, and Spring resource servers treat it as a one-element list.

**Automated tests** (`./mvnw clean verify`):

| Test | Needs DB | Covers |
|---|---|---|
| `SigningKeysTest` | no | Loading the PKCS12 key, explicit or thumbprint `kid`, fail-fast without a key, dev ephemeral key, wrong or missing password (never leaked). Uses the **test-only** keystore `src/test/resources/test-signing-keystore.p12`. |
| `AccessTokenCustomizerTest` | no | `aud = platform-api` on access tokens, ID tokens untouched, no roles claims. |
| `AuthorizationServerIntegrationTest` | **yes** | Flyway V1 and V2 applied, dev client seeded with a `{bcrypt}` secret, `client_credentials` token (`iss`, `aud`, `kid`, 15 min TTL, persisted in `oauth2_authorization`), wrong secret → 401, JWKS has no private parts, discovery issuer, ping 200/401, HTML authorize → 302 `/login`, public health. |

The integration test uses **Testcontainers MySQL** when Docker is available. Without Docker, set `IT_DB_URL`/`IT_DB_USERNAME`/`IT_DB_PASSWORD` to run it against an existing database, e.g.

```bash
IT_DB_URL='jdbc:mysql://localhost:3306/identity_it?preserveInstants=true&connectionTimeZone=UTC&forceConnectionTimeZoneToSession=true' \
IT_DB_USERNAME=identity IT_DB_PASSWORD=identity ./mvnw clean verify
```

If neither is available, it is reported as **skipped** (9 tests), not passed. Eureka is disabled in tests.

## 8. Security notes

- **Signing:** RSA (RS256) with an explicit `kid`. Outside `dev`, the key must come from a keystore; startup fails otherwise. In `dev` without a keystore, an **ephemeral** key is generated: tokens become invalid on restart and don't work across replicas (WARN logged).
- **Client secrets** are stored with `DelegatingPasswordEncoder` (`{bcrypt}…`). Argon2id can be adopted later without migrating existing hashes. Secrets are never logged.
- **Persistence:** OAuth2 authorizations, consents and clients are stored in MySQL, not in memory. Sessions are stored in `SPRING_SESSION`, so login state survives restarts and is shared by replicas.
- **Endpoints:** `/api/**` is stateless with JWT only. SAS endpoints enforce client authentication where the spec requires it. Form login keeps Spring Security's CSRF protection.
- **Dev-only:** the `dev` profile (ephemeral key, seeded `platform-dev-client` / `dev-secret`), the DB defaults `identity`/`identity`, the compose credentials, the `http://` URLs, and the test keystore. **Never seed clients outside `dev`**; the seeder is `@Profile("dev")`.
- **Login:** e-mail + password of an ACTIF account in `users` (bcrypt). Deactivated accounts cannot log in, and their refresh tokens stop working (checked at every token issuance).
- **Account management** (`/api/v1/ins/comptes/**`) requires a `SUPER_ADMIN` user token or the scope `comptes.gestion` (method security). In dev only the seeded back-office client has the scope. `/comptes/super-admins` accepts `SUPER_ADMIN` users only, so a machine client can never create an administrator.
- **Super admin bootstrap:** never promotes an existing account of another role (startup fails instead), never overwrites the password of an active super admin, and the last active super admin cannot be deactivated (`422 DERNIER_SUPER_ADMIN`). Recovery when no administrator is left: set `SUPER_ADMIN_*` and restart (an inactive super admin with that e-mail is reactivated with the new password).
- **Errors** never expose stack traces or internal messages; 5xx are logged with the `correlation_id` returned to the client.

## 9. Production TODOs

- **Key management:** store the keystore in a secret manager or KMS/HSM, with no key files in images.
- **Key rotation:** publish the next key in the JWKS before signing with it, keep the old key until the longest token TTL has passed, then remove it. That needs a multi-key `JWKSource` instead of `ImmutableJWKSet` with one key. Resource servers re-fetch the JWKS when they see an unknown `kid`.
- **TLS** everywhere, with an `https://` issuer and `server.forward-headers-strategy` matched to the real proxy chain.
- **Client registration:** manage production clients through a controlled process (admin API or migration), with no dev seeding.
- **Super admin:** set `SUPER_ADMIN_PASSWORD` from a secret store, change it after the first login, and consider unsetting the variables once the account exists. Add MFA for `SUPER_ADMIN` logins.
- **Database:** a dedicated least-privilege user (DML only; a separate migration user for Flyway), backups and point-in-time recovery, TLS to MySQL, and periodic purging of expired `oauth2_authorization` rows.
- **Hardening:** rate limiting and lockout on `/oauth2/token` and `/login` (at the gateway), audit logging of token issuance, and an Argon2id upgrade path.
- **Actuator:** keep `health`/`info` only, or use a separate private management port.
- **Observability:** tracing (Micrometer Tracing + OTLP), and metrics on token issuance and failures.
- **Eureka:** authenticated or TLS registry URLs and several registry peers. On multi-NIC hosts, set `EUREKA_INSTANCE_IP_ADDRESS` (in local tests the instance advertised a Hyper-V adapter IP).
- **Resilience:** connection-pool sizing and DB timeouts.

## 10. Extension points

**Extending the domain**
1. **Schema:** add Flyway migrations starting at **`V6__...`** in `src/main/resources/db/migration` (`V1` to `V5` are taken; never edit an applied migration). JPA entities must match because `ddl-auto` is `validate`.
2. **Errors:** throw the typed exceptions of `com.g1.msidentiteins.web` (`BadRequestException`, `ForbiddenException`, `NotFoundException`, `ConflictException`, `BusinessRuleException`) with a stable business code. The status follows from the type and the advice renders the uniform format.
3. **Patient accounts / `ins` claim:** see the `TODO(account-domain)` in [`AccessTokenCustomizer`](src/main/java/com/g1/msidentiteins/security/AccessTokenCustomizer.java).
4. **Login UI:** replace the default login page with a custom one via `.formLogin(form -> form.loginPage("/login"))`, and keep it reachable through the gateway's `/login` route.
5. **REST endpoints:** put account-domain APIs under **`/api/v1/ins/**`**, the gateway's prefix for this service (platform routing convention, forwarded without rewriting). The `/api/**` resource-server chain already protects them with JWT.

**How business services validate tokens.** Each service validates the forwarded JWT itself, with the same three values as the gateway:

| Setting | Value (local) |
|---|---|
| Issuer (`iss`) | `IDENTITY_ISSUER` = `http://localhost:8001` |
| JWKS URI | `http://localhost:8001/oauth2/jwks` (direct URL, not `lb://`) |
| Audience (`aud`) | `platform-api` |

For Spring Boot services:

```yaml
spring:
  security:
    oauth2:
      resourceserver:
        jwt:
          jwk-set-uri: ${IDENTITY_JWK_SET_URI:http://localhost:8001/oauth2/jwks}
          issuer-uri: ${IDENTITY_ISSUER:http://localhost:8001}
          audiences: ${JWT_AUDIENCE:platform-api}
```

Other stacks (FastAPI, NestJS, Go) should use a JOSE library that verifies RS256 with keys from the JWKS URI, selected by `kid` and cached with refresh on an unknown `kid`. They must check `iss`, `aud`, `exp` and `nbf`.

## 11. Accounts, login and token claims

**Accounts** (every role except PATIENT) are managed under `/api/v1/ins/comptes/**`, one resource per role (e.g. `/medecins`, `/receptionnistes`, `/chercheurs`, `/super-admins`). Who may call them:

| Caller | Ordinary accounts | `/comptes/super-admins` |
|---|---|---|
| `SUPER_ADMIN` user (logged in, `roles: ["SUPER_ADMIN"]`) | yes | yes |
| Machine client with scope **`comptes.gestion`** (dev: `platform-backoffice`) | yes | **no** (403) |
| Any other token | 403 | 403 |

**Super admin (`SUPER_ADMIN`).** The platform administrator: a plain account (no établissement) that logs in like everyone else and gets `roles: ["SUPER_ADMIN"]`. The first one is created at startup from `SUPER_ADMIN_EMAIL` / `SUPER_ADMIN_PASSWORD` when no active super admin exists (in dev: `superadmin@smart-health.local` / `superadmin-dev-secret`). It can then create more super admins (`POST /api/v1/ins/comptes/super-admins`); the last active one cannot be deactivated.

**Downstream services** protect their own management endpoints by checking the role in the token, e.g. Spring: `@PreAuthorize("hasRole('SUPER_ADMIN')")` after mapping the `roles` claim to `ROLE_*` authorities (FastAPI / NestJS: `"SUPER_ADMIN" in claims["roles"]`). ms-identite-ins does not decide what a super admin may do in other services; each service owns that rule.

Machine-to-machine example with the dev back-office client:

```bash
TOKEN=$(curl -s -u platform-backoffice:backoffice-secret -d grant_type=client_credentials -d scope=comptes.gestion \
  http://localhost:8080/oauth2/token | python -c "import sys,json; print(json.load(sys.stdin)['access_token'])")
curl -s -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" http://localhost:8080/api/v1/ins/comptes/medecins \
  -d '{"compte": {"nom": "Benali", "prenom": "Karim", "email": "dr@example.ma", "password": "motdepasse-solide"},
       "specialite": "Cardiologie", "affectations": [{"etablissement_id": "CHU_RABAT", "service_affectation": "Cardiologie"}]}'
```

**Login** (frontends): OAuth2 authorization code + PKCE with `platform-dev-client` (dev). The login form takes the account **e-mail** and **password**; only ACTIF accounts can log in. A médecin or déclarant selects the établissement of the session by adding **`etablissement_id`** to the authorize request:

```
GET /oauth2/authorize?response_type=code&client_id=platform-dev-client&scope=openid
    &redirect_uri=http://localhost:3000/callback&code_challenge=...&code_challenge_method=S256&state=...
    &etablissement_id=CHU_RABAT
```

**Access-token claims** for user logins (`client_credentials` tokens only carry `scope`):

| Claim | Content |
|---|---|
| `sub` | Login identifier (e-mail) |
| `uid` | Account id (`users.id`, as a string): the unique identifier other services (e.g. ms-recherche) link to |
| `email` | Account e-mail |
| `roles` | The account role, e.g. `["MEDECIN"]` or `["SUPER_ADMIN"]` |
| `etablissements` | MEDECIN / DECLARANT_HOPITAL / RECEPTIONNISTE only: authorised établissements (ACTIVE affectations) |
| `etablissement_actif` | The requested `etablissement_id`, or the only authorised établissement; absent if there are several and none was chosen |
| `iss`, `aud` | Issuer and `platform-api` |

To switch établissement, log in again with another `etablissement_id`. Requesting an établissement the user is not authorised for, or refreshing a token of a deactivated account, fails with the standard OAuth2 errors `invalid_request` / `invalid_grant`.

## 12. Error format

Every error from `/api/**` (business rules, validation, missing or invalid token, missing permission, unknown path, unexpected failure) has the same JSON shape. Success responses are not wrapped. OAuth2 endpoints (`/oauth2/*`) keep the standard OAuth2 error format (`error`, `error_description`).

```json
{
  "status": 409,
  "error": "Conflict",
  "code": "EMAIL_DEJA_UTILISE",
  "message": "Cette adresse e-mail est déjà utilisée.",
  "path": "/api/v1/ins/comptes/medecins",
  "timestamp": "2026-11-29T21:40:00Z",
  "correlation_id": "6f1c2b6e-...",
  "details": []
}
```

- `code`: stable, for program logic (frontend `switch`). `message`: human-readable (French), may change.
- `details`: field errors for `VALIDATION_ERROR` / `MALFORMED_REQUEST`, with JSON field names (e.g. `{"field": "compte.email", "message": "..."}`); empty otherwise.
- `correlation_id`: also in the `X-Correlation-ID` response header. Send your own (letters, digits, `.`, `_`, `-`, max 64) to trace a request end to end, and quote it when reporting a 500.

| Status | Meaning | Codes |
|---|---|---|
| 400 | Invalid request | `VALIDATION_ERROR`, `MALFORMED_REQUEST`, `MISSING_PARAMETER`, `INVALID_PARAMETER`, `INVALID_SORT`; business: `DATES_MANDAT_INVALIDES`, `SERVICE_AFFECTATION_INVALIDE`, `INVALID_INS`, `INVALID_CNIE`, `SAME_INS` |
| 401 | Missing or invalid token | `UNAUTHENTICATED` |
| 403 | Authenticated but not allowed | `FORBIDDEN` |
| 404 | Not found | `RESOURCE_NOT_FOUND`; business: `COMPTE_INTROUVABLE`, `AFFECTATION_INTROUVABLE`, `INS_NOT_FOUND`, `SOURCE_INS_NOT_FOUND`, `TARGET_INS_NOT_FOUND` |
| 405 / 406 / 415 | Wrong method / response format / content type | `METHOD_NOT_ALLOWED`, `NOT_ACCEPTABLE`, `UNSUPPORTED_MEDIA_TYPE` |
| 409 | Conflict with existing data or state | `DATA_CONFLICT`; business: `EMAIL_DEJA_UTILISE`, `IDENTIFIANT_DEJA_UTILISE`, `AFFECTATION_EN_DOUBLE`, `AFFECTATION_ACTIVE_EXISTANTE`, `INS_MERGED`, `TARGET_IS_MERGED`, `MERGE_TARGET_MISMATCH`, `SOURCE_ALREADY_MERGED`, `SOURCE_NOT_MERGED` |
| 422 | Valid request, forbidden by a business rule | `AFFECTATION_NON_AUTORISEE`, `ROLE_NON_SUPPORTE` |
| 500 / 503 | Unexpected failure / unavailable | `INTERNAL_ERROR`, `SERVICE_UNAVAILABLE` (no internal details) |

Errors produced before the request reaches this service (gateway `429` rate limit, gateway `503` circuit-breaker fallback in `application/problem+json`) come from the api-gateway and do not use this format.
