# syntax=docker/dockerfile:1
# API gateway: public entry point (JWT validation, routing via Eureka, rate limiting with Redis).
# Build:  docker build -t smart-health/api-gateway:latest .      (or: docker compose build)
# Runtime configuration comes only from environment variables (see .env.example and DEPLOYMENT.md).

# ---- 1. Build the Spring Boot jar (tests run in development / CI: they need MySQL / Redis) ----
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build
# Dependencies first, in their own layer: rebuilt only when pom.xml changes.
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
RUN mvn -B -q -DskipTests package && cp target/api-gateway-*.jar app.jar

# ---- 2. Runtime image: JRE only, non-root user ----
FROM eclipse-temurin:21-jre-alpine
RUN addgroup -S app && adduser -S -G app app
WORKDIR /app
COPY --from=build --chown=app:app /build/app.jar app.jar
USER app

ENV TZ=UTC \
    SERVER_PORT=8080 \
    JAVA_OPTS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError"
EXPOSE 8080

# Liveness only: the overall /actuator/health also reports Redis and downstream breakers.
HEALTHCHECK --interval=15s --timeout=5s --start-period=90s --retries=5 \
    CMD wget -qO- "http://127.0.0.1:${SERVER_PORT}/actuator/health/liveness" > /dev/null || exit 1

# exec: java is PID 1 and receives SIGTERM on `docker stop` (graceful shutdown, Eureka deregistration).
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]
