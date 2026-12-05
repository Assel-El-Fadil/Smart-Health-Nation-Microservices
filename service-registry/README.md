# service-registry

Netflix **Eureka Server** for the Smart Health Nation platform. Services register their network
location here, and other services (and the API gateway) look them up by name.

## 1. Purpose

**What it does**
- Accepts registrations, heartbeats (lease renewals) and deregistrations over Eureka's REST API (`/eureka/**`).
- Keeps the registry **in memory**. There is no database; clients re-register after a restart.
- Serves the registry to clients, for example the gateway resolving `lb://ms-identite-ins`.
- Shows a dashboard at `/`.

**What it deliberately does not do**
- It does **not** authenticate users or validate tokens. That is the job of `ms-identite-ins` and `api-gateway`.
- It does **not** route traffic or hold business logic.
- In this local setup it does **not** require authentication from Eureka clients (see [Security notes](#8-security-notes)).

## 2. Place in the architecture

```
   ┌────────────────────────┐   register + heartbeat (30 s)   ┌──────────────────────┐
   │ api-gateway :8080      │────────────────────────────────►│ service-registry     │
   │ (Eureka client)        │◄──── fetch registry (30 s) ─────│ :8761  Eureka Server │
   └──────────┬─────────────┘                                  │ in-memory registry   │
              │ lb://ms-identite-ins                           └──────────▲───────────┘
              ▼                                                           │
   ┌────────────────────────┐   register + heartbeat (30 s)               │
   │ ms-identite-ins :8001  │─────────────────────────────────────────────┘
   │ (Eureka client)        │
   └────────────────────────┘
```

Service names in the registry are the upper-cased `spring.application.name`, for example `API-GATEWAY` and `MS-IDENTITE-INS`.

## 3. Tech stack and key dependencies

| | |
|---|---|
| Java | 21 |
| Spring Boot | 3.5.16 (`spring-boot-starter-parent`) |
| Spring Cloud | 2025.0.3 (BOM) |
| Dependencies | `spring-cloud-starter-netflix-eureka-server`, `spring-boot-starter-actuator`; test: `spring-boot-starter-test` |
| Build | Maven Wrapper (`./mvnw`) |

The main class [`ServiceRegistryApplication`](src/main/java/com/g1/serviceregistry/ServiceRegistryApplication.java) only carries `@EnableEurekaServer`. Everything else is configuration.

## 4. Configuration

[`application.yml`](src/main/resources/application.yml) holds the shared settings. [`application-dev.yml`](src/main/resources/application-dev.yml) holds dev-only settings: self-preservation off and 10 s eviction, so stopped local instances disappear quickly.

| Environment variable | Default | Description |
|---|---|---|
| `SERVER_PORT` | `8761` | HTTP port (dashboard, REST API, actuator). |
| `SPRING_PROFILES_ACTIVE` | *(none)* | `dev` for local development tweaks. |
| `EUREKA_INSTANCE_HOSTNAME` | `localhost` | Hostname this node advertises. |
| `EUREKA_INSTANCE_PREFER_IP_ADDRESS` | `false` | Advertise the IP instead of the hostname (containers). |
| `EUREKA_REGISTER_WITH_EUREKA` | `false` | Standalone: don't register with itself. Set `true` in a peer cluster. |
| `EUREKA_FETCH_REGISTRY` | `false` | Standalone: don't fetch its own registry. Set `true` in a peer cluster. |
| `EUREKA_PEER_URLS` | `http://${EUREKA_INSTANCE_HOSTNAME}:${SERVER_PORT}/eureka/` | Comma-separated peer URLs (peer replication). |
| `EUREKA_SELF_PRESERVATION` | `true` (`false` with `dev`) | Self-preservation mode. Keep `true` in production. |
| `EUREKA_RENEWAL_PERCENT_THRESHOLD` | `0.85` | Self-preservation threshold. |
| `EUREKA_EVICTION_INTERVAL_MS` | `60000` (`10000` with `dev`) | How often expired leases are evicted. |
| `EUREKA_RESPONSE_CACHE_UPDATE_INTERVAL_MS` | `30000` | Refresh interval of the read-only response cache behind `GET /eureka/apps`. |
| `EUREKA_DASHBOARD_ENABLED` | `true` | Dashboard at `/`. |

Actuator exposes only `health` and `info`. Health details are shown only to authorized callers, and since this service has no authentication, that means never.

## 5. Running locally

**Deploying on Proxmox (Docker):** see [DEPLOYMENT.md](DEPLOYMENT.md). The [Dockerfile](Dockerfile) builds the image, [docker-compose.yml](docker-compose.yml) runs it, and [.env.example](.env.example) lists the deployment settings.

Prerequisite: JDK 21. Start order for the platform: **service-registry → ms-identite-ins → api-gateway**.

```bash
cd service-registry
./mvnw spring-boot:run                                   # Windows: mvnw.cmd spring-boot:run
# or with dev tweaks:
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
# or from the jar:
./mvnw clean package && java -jar target/service-registry-0.0.1-SNAPSHOT.jar
```

## 6. Endpoints

| URL | Purpose |
|---|---|
| http://localhost:8761/ | Eureka dashboard |
| http://localhost:8761/eureka/apps | Full registry (`Accept: application/json` for JSON, otherwise XML) |
| http://localhost:8761/eureka/apps/{APP} | All instances of one service |
| http://localhost:8761/actuator/health (+ `/liveness`, `/readiness`) | Health and probes |
| http://localhost:8761/actuator/info | Application info |

**Eureka REST API (for non-Spring clients).** Base path `/eureka`.

| Operation | Request | Success |
|---|---|---|
| Register | `POST /apps/{APP}` with JSON `{"instance": {...}}` | `204` |
| Heartbeat | `PUT /apps/{APP}/{instanceId}` | `200` (`404` means register again) |
| Deregister | `DELETE /apps/{APP}/{instanceId}` | `200` |
| Query | `GET /apps`, `GET /apps/{APP}`, `GET /apps/{APP}/{instanceId}`, `GET /vips/{vip}` | `200` |
| Take out of service | `PUT /apps/{APP}/{instanceId}/status?value=OUT_OF_SERVICE` | `200` |

Example registration from any language (here `curl`):

```bash
curl -i -X POST http://localhost:8761/eureka/apps/MS-EXAMPLE -H "Content-Type: application/json" -d '{
  "instance": {
    "instanceId": "ms-example:10.0.0.12:8004", "hostName": "10.0.0.12", "app": "MS-EXAMPLE",
    "ipAddr": "10.0.0.12", "vipAddress": "ms-example", "secureVipAddress": "ms-example", "status": "UP",
    "port": {"$": 8004, "@enabled": "true"}, "securePort": {"$": 443, "@enabled": "false"},
    "healthCheckUrl": "http://10.0.0.12:8004/health",
    "dataCenterInfo": {"@class": "com.netflix.appinfo.InstanceInfo$DefaultDataCenterInfo", "name": "MyOwn"},
    "leaseInfo": {"renewalIntervalInSecs": 30, "durationInSecs": 90},
    "metadata": {"framework": "fastapi"}
  }}'
```

A compatible client must register on startup and send a heartbeat every 30 s. It must register again when a heartbeat returns `404`, and deregister on shutdown. It must advertise an address that other hosts can reach. Expiry and discovery can lag by roughly 30 s (server response cache) plus 30 s (client cache).

## 7. Verifying it works

```bash
curl -s http://localhost:8761/actuator/health
# {"status":"UP","groups":["liveness","readiness"]}

curl -s -H "Accept: application/json" http://localhost:8761/eureka/apps
# {"applications":{...,"application":[...]}}  - once the other services run, it lists
# API-GATEWAY and MS-IDENTITE-INS (also visible on http://localhost:8761/)

curl -s -o /dev/null -w "%{http_code}\n" http://localhost:8761/actuator/metrics
# 404 (not exposed)
```

Automated tests: `./mvnw clean verify` runs 13 tests. They cover startup, dashboard, health/info, endpoint exposure, and the full register → heartbeat → discover → deregister lifecycle over plain HTTP (no Eureka client library), including multiple instances per service.

## 8. Security notes

- **No authentication is configured, on purpose, for local development.** Anyone who can reach port 8761 can register or deregister instances, which could hijack traffic. Never expose this port publicly or route it through the API gateway.
- Only `health` and `info` are exposed through actuator, with no health details.
- The dashboard reveals the internal topology.

## 9. Production TODOs

- **Network controls:** reachable only from the platform network (Docker network, Kubernetes NetworkPolicy, security groups).
- **TLS:** terminate TLS in front of the registry or enable `server.ssl.*`, and use `https://` in every client's `EUREKA_URL` and in `EUREKA_PEER_URLS`.
- **Protect the registration endpoints:** add `spring-boot-starter-security` with HTTP Basic (clients use `https://user:pass@host:8761/eureka/`) or mTLS. Disable CSRF for `/eureka/**`, keep `/actuator/health/**` open, and load credentials from a secret store.
- **Peer replication:** run at least two nodes. Set `EUREKA_REGISTER_WITH_EUREKA=true`, `EUREKA_FETCH_REGISTRY=true` and `EUREKA_PEER_URLS=<other nodes>`, and list all peers in each client's `EUREKA_URL`.
- Keep self-preservation **enabled**, and turn off or protect the dashboard.
- **Observability:** metrics (Prometheus) on a private management port, and alerts on renewal rate and self-preservation.

## 10. Extension points

- **New Spring Boot services:** add `spring-cloud-starter-netflix-eureka-client`, set `spring.application.name` and `eureka.client.service-url.defaultZone=${EUREKA_URL:http://localhost:8761/eureka/}`. Optionally set `eureka.instance.prefer-ip-address: true`.
- **Non-Spring services** (FastAPI, NestJS, Go, …): use a Eureka client library or the REST calls above.
- **Multi-NIC machines:** if a service advertises the wrong IP (for example a Hyper-V or WSL adapter), set `EUREKA_INSTANCE_IP_ADDRESS` on that service, or restrict `SPRING_CLOUD_INETUTILS_PREFERRED_NETWORKS`.
