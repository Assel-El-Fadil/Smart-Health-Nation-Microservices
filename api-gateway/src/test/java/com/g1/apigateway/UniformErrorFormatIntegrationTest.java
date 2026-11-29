package com.g1.apigateway;

import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.EntityExchangeResult;
import org.springframework.test.web.reactive.server.WebTestClient;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Errors produced by the gateway itself use the platform's uniform JSON error format
 * ({@code status, error, code, message, path, timestamp, correlation_id, details}), while errors
 * returned by downstream services pass through unchanged. Real Netty server; a stub identity
 * service serves the JWKS and records what the gateway forwards.
 */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"eureka.client.enabled=false", "management.health.redis.enabled=false"})
class UniformErrorFormatIntegrationTest {

    private static final String ISSUER = "http://localhost:8001";
    private static final String AUDIENCE = "platform-api";
    private static final String DOWNSTREAM_ERROR =
            "{\"status\":409,\"error\":\"Conflict\",\"code\":\"EMAIL_DEJA_UTILISE\",\"message\":\"déjà utilisée\"}";

    private static final RSAKey SIGNING_KEY = generateKey();
    private static final AtomicReference<String> FORWARDED_CORRELATION_ID = new AtomicReference<>();
    private static final HttpServer IDENTITY_STUB = startStub();

    @Autowired
    private WebTestClient client;

    @DynamicPropertySource
    static void stub(DynamicPropertyRegistry registry) {
        String base = "http://localhost:" + IDENTITY_STUB.getAddress().getPort();
        registry.add("IDENTITY_SERVICE_URI", () -> base);
        registry.add("spring.security.oauth2.resourceserver.jwt.jwk-set-uri", () -> base + "/oauth2/jwks");
    }

    @AfterAll
    static void stopStub() {
        IDENTITY_STUB.stop(0);
    }

    @BeforeEach
    void reset() {
        FORWARDED_CORRELATION_ID.set(null);
    }

    // ------------------------------------------------------------------ security errors

    @Test
    void missingTokenIsA401WithTheUniformBodyAndTheBearerHeader() {
        EntityExchangeResult<byte[]> result = expectUniform(client.get().uri("/api/v1/ins/ping").exchange(),
                401, "UNAUTHENTICATED", "/api/v1/ins/ping");

        assertThat(result.getResponseHeaders().getFirst(HttpHeaders.WWW_AUTHENTICATE)).startsWith("Bearer");
        assertThat(FORWARDED_CORRELATION_ID.get()).as("never reached the backend").isNull();
    }

    @Test
    void invalidTokenIsA401WithTheUniformBody() {
        EntityExchangeResult<byte[]> result = expectUniform(client.get().uri("/api/v1/ins/ping")
                .header(HttpHeaders.AUTHORIZATION, "Bearer not-a-jwt").exchange(), 401, "UNAUTHENTICATED", "/api/v1/ins/ping");

        assertThat(result.getResponseHeaders().getFirst(HttpHeaders.WWW_AUTHENTICATE)).contains("invalid_token");
    }

    // ------------------------------------------------------------------ routing errors

    @Test
    void unknownRouteIsA404WithTheUniformBody() {
        expectUniform(client.get().uri("/api/v1/unrouted").header(HttpHeaders.AUTHORIZATION, bearer()).exchange(),
                404, "RESOURCE_NOT_FOUND", "/api/v1/unrouted");
    }

    @Test
    void routeWithoutAvailableInstanceIsA503WithTheUniformBody() {
        // /api/v1/fse/** -> lb://ms-facturation-amo: no instance registered (Eureka disabled in this test)
        expectUniform(client.get().uri("/api/v1/fse/factures").header(HttpHeaders.AUTHORIZATION, bearer()).exchange(),
                503, "SERVICE_UNAVAILABLE", "/api/v1/fse/factures");
    }

    // ------------------------------------------------------------------ correlation id

    @Test
    void callerCorrelationIdIsForwardedDownstreamAndEchoedOnce() {
        EntityExchangeResult<byte[]> result = client.get().uri("/api/v1/ins/ping")
                .header(HttpHeaders.AUTHORIZATION, bearer())
                .header("X-Correlation-ID", "front-42")
                .exchange()
                .expectStatus().isOk()
                .expectBody().returnResult();

        assertThat(FORWARDED_CORRELATION_ID.get()).isEqualTo("front-42");
        assertThat(result.getResponseHeaders().get("X-Correlation-ID")).containsExactly("front-42");
    }

    @Test
    void forgedCorrelationIdIsReplacedEverywhere() {
        EntityExchangeResult<byte[]> result = client.get().uri("/api/v1/ins/ping")
                .header(HttpHeaders.AUTHORIZATION, bearer())
                .header("X-Correlation-ID", "<script>")
                .exchange()
                .expectStatus().isOk()
                .expectBody().returnResult();

        String generated = result.getResponseHeaders().getFirst("X-Correlation-ID");
        assertThat(generated).isNotEqualTo("<script>").matches("[0-9a-f-]{36}");
        assertThat(FORWARDED_CORRELATION_ID.get()).isEqualTo(generated);
    }

    // ------------------------------------------------------------------ downstream errors

    @Test
    void downstreamErrorBodiesPassThroughUnchanged() {
        EntityExchangeResult<byte[]> result = client.get().uri("/api/v1/ins/conflict")
                .header(HttpHeaders.AUTHORIZATION, bearer())
                .exchange()
                .expectStatus().isEqualTo(409)
                .expectBody().returnResult();

        assertThat(new String(result.getResponseBody(), StandardCharsets.UTF_8)).isEqualTo(DOWNSTREAM_ERROR);
    }

    // ------------------------------------------------------------------ helpers

    private static EntityExchangeResult<byte[]> expectUniform(WebTestClient.ResponseSpec response, int status,
                                                              String code, String path) {
        EntityExchangeResult<byte[]> result = response
                .expectStatus().isEqualTo(status)
                .expectHeader().contentType(MediaType.APPLICATION_JSON)
                .expectBody()
                .jsonPath("$.status").isEqualTo(status)
                .jsonPath("$.error").isNotEmpty()
                .jsonPath("$.code").isEqualTo(code)
                .jsonPath("$.message").isNotEmpty()
                .jsonPath("$.path").isEqualTo(path)
                .jsonPath("$.timestamp").isNotEmpty()
                .jsonPath("$.correlation_id").isNotEmpty()
                .jsonPath("$.details").isArray()
                .returnResult();
        String body = new String(result.getResponseBody(), StandardCharsets.UTF_8);
        String header = result.getResponseHeaders().getFirst("X-Correlation-ID");
        assertThat(body).contains("\"correlation_id\":\"" + header + "\"");
        return result;
    }

    private static String bearer() {
        try {
            Instant now = Instant.now();
            SignedJWT jwt = new SignedJWT(
                    new JWSHeader.Builder(JWSAlgorithm.RS256).keyID(SIGNING_KEY.getKeyID()).type(JOSEObjectType.JWT).build(),
                    new JWTClaimsSet.Builder()
                            .issuer(ISSUER)
                            .subject("platform-dev-client")
                            .audience(List.of(AUDIENCE))
                            .issueTime(Date.from(now))
                            .notBeforeTime(Date.from(now))
                            .expirationTime(Date.from(now.plus(Duration.ofMinutes(5))))
                            .jwtID(UUID.randomUUID().toString())
                            .build());
            jwt.sign(new RSASSASigner(SIGNING_KEY));
            return "Bearer " + jwt.serialize();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static RSAKey generateKey() {
        try {
            return new RSAKeyGenerator(2048).keyID(UUID.randomUUID().toString()).generate();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static HttpServer startStub() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
            server.createContext("/oauth2/jwks", exchange ->
                    respond(exchange, 200, new JWKSet(SIGNING_KEY.toPublicJWK()).toString()));
            server.createContext("/api/v1/ins/conflict", exchange -> {
                FORWARDED_CORRELATION_ID.set(exchange.getRequestHeaders().getFirst("X-Correlation-ID"));
                respond(exchange, 409, DOWNSTREAM_ERROR);
            });
            server.createContext("/", exchange -> {
                FORWARDED_CORRELATION_ID.set(exchange.getRequestHeaders().getFirst("X-Correlation-ID"));
                respond(exchange, 200, "{\"status\":\"ok\"}");
            });
            server.start();
            return server;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void respond(HttpExchange exchange, int status, String json) throws IOException {
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }
}
