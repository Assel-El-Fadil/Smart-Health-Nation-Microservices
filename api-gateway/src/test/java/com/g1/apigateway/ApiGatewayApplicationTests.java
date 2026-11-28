package com.g1.apigateway;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.AutoConfigureWebTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.reactive.server.WebTestClient;

import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.mockJwt;

/**
 * Context load and security rules, using the mocked-JWT support of spring-security-test
 * (no identity service needed). Eureka registration is disabled.
 */
// Redis health disabled: this class is about security/routing and must not depend on Redis.
@SpringBootTest(properties = {"eureka.client.enabled=false", "management.health.redis.enabled=false"})
@AutoConfigureWebTestClient
class ApiGatewayApplicationTests {

    @Autowired
    private WebTestClient webTestClient;

    @Test
    void contextLoads() {
    }

    /** One path per prefix of the platform routing convention (see README). */
    @ParameterizedTest
    @ValueSource(strings = {
            "/api/v1/fse/x", "/api/v1/fraude/x", "/api/v1/sentinel/x", "/api/v1/citizen/x",
            "/api/v1/entrepot/x", "/api/v1/recherche/x", "/api/v1/complications/x", "/api/v1/ai-grc/x",
            "/api/v1/certification/x", "/api/v1/macert/x", "/fhir/v1/mdp/x", "/fhir/v1/exchange/x",
            "/api/v1/discharge/x", "/api/v1/scribe/x", "/api/v1/ins/x"})
    void conventionRoutesRequireJwtAndExist(String path) {
        webTestClient.get().uri(path).exchange().expectStatus().isUnauthorized();

        // With a JWT the route matches; no instance is registered (Eureka disabled) -> 503, not 404.
        webTestClient.mutateWith(mockJwt()).get().uri(path).exchange().expectStatus().isEqualTo(503);
    }

    @Test
    void protectedPathWithoutTokenReturns401WithoutRedirect() {
        webTestClient.get().uri("/api/v1/ins/ping")
                .exchange()
                .expectStatus().isUnauthorized()
                .expectHeader().valueMatches("WWW-Authenticate", "Bearer.*")
                .expectHeader().doesNotExist("Location");
    }

    @Test
    void healthEndpointIsPublic() {
        webTestClient.get().uri("/actuator/health")
                .exchange()
                .expectStatus().isOk()
                .expectBody().jsonPath("$.status").isEqualTo("UP");
    }

    @Test
    void authenticatedRequestPassesSecurity() {
        // No route matches this path: 404 proves the request got past authentication.
        webTestClient.mutateWith(mockJwt())
                .get().uri("/api/unrouted")
                .exchange()
                .expectStatus().isNotFound();
    }

    @Test
    void nonExposedActuatorEndpointsAreNotPublic() {
        webTestClient.get().uri("/actuator/env")
                .exchange()
                .expectStatus().isUnauthorized();
    }
}
