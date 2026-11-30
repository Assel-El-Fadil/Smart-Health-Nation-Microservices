package com.g1.apigateway.resilience;

import com.g1.apigateway.support.TestRedis;
import com.github.tomakehurst.wiremock.WireMockServer;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.data.redis.core.ScanOptions;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.EntityExchangeResult;
import org.springframework.test.web.reactive.server.WebTestClient;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.any;
import static com.github.tomakehurst.wiremock.client.WireMock.anyUrl;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static com.github.tomakehurst.wiremock.stubbing.Scenario.STARTED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.mockJwt;
import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.springSecurity;

/**
 * RequestRateLimiter with a real Redis (Testcontainers, or TEST_REDIS_HOST). Token route uses the
 * production defaults (replenish 1/s, burst 10, per IP); the API route is lowered to burst 3 to
 * keep the test short. Real server on a random port, so the client IP is the TCP peer (127.0.0.1).
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "RATE_LIMIT_TOKEN_REPLENISH_RATE=1",
        "RATE_LIMIT_TOKEN_BURST_CAPACITY=10",
        "RATE_LIMIT_API_REPLENISH_RATE=1",
        "RATE_LIMIT_API_BURST_CAPACITY=3",
        "RATE_LIMIT_TRUSTED_PROXIES=0",
        "CB_SLIDING_WINDOW_SIZE=100",      // breaker metrics must hold every call of a test
        "CB_MINIMUM_NUMBER_OF_CALLS=100"
})
@ActiveProfiles("test")
@EnabledIf(value = "com.g1.apigateway.support.TestRedis#available",
        disabledReason = "Needs Docker (Testcontainers Redis) or an existing Redis via TEST_REDIS_HOST/TEST_REDIS_PORT")
class RateLimitingIntegrationTest {

    private static final String TOKEN = "/oauth2/token";
    private static final String PING = "/api/v1/ins/ping";
    private static final WireMockServer IDENTITY = new WireMockServer(wireMockConfig().dynamicPort());

    static {
        IDENTITY.start();
    }

    @Autowired
    private WebTestClient client;            // bound to the live server

    @Autowired
    private ApplicationContext context;

    @Autowired
    private ReactiveStringRedisTemplate redis;

    @Autowired
    private CircuitBreakerRegistry registry;

    private WebTestClient mockClient;       // bound to the context: allows mockJwt()
    private CircuitBreaker breaker;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("IDENTITY_SERVICE_URI", IDENTITY::baseUrl);
        TestRedis.register(registry);
    }

    @AfterAll
    static void stop() {
        IDENTITY.stop();
    }

    @BeforeEach
    void setUp() {
        deleteRateLimitKeys();
        IDENTITY.resetAll();
        IDENTITY.stubFor(any(anyUrl()).willReturn(aResponse().withStatus(200)
                .withHeader("Content-Type", "application/json").withBody("{\"status\":\"ok\"}")));
        mockClient = WebTestClient.bindToApplicationContext(context).apply(springSecurity()).configureClient().build();
        breaker = registry.circuitBreaker("ms-identite-ins");
        breaker.reset();
    }

    @AfterEach
    void cleanUp() {
        deleteRateLimitKeys();   // do not leave drained buckets behind for other test classes
    }

    @Test
    void tokenEndpointReturns429AfterBurstWithRateLimitHeaders() {
        List<EntityExchangeResult<byte[]>> results = postTokens(13, null);

        assertThat(results.subList(0, 10)).allSatisfy(r -> assertThat(r.getStatus()).isEqualTo(HttpStatus.OK));
        List<EntityExchangeResult<byte[]>> limited = results.stream()
                .filter(r -> r.getStatus() == HttpStatus.TOO_MANY_REQUESTS).toList();
        assertThat(limited).hasSizeGreaterThanOrEqualTo(2);
        EntityExchangeResult<byte[]> first429 = limited.get(0);
        assertThat(first429.getResponseHeaders().getFirst("X-RateLimit-Remaining")).isEqualTo("0");
        assertThat(first429.getResponseHeaders().getFirst("X-RateLimit-Burst-Capacity")).isEqualTo("10");
        assertThat(first429.getResponseHeaders().getFirst("X-RateLimit-Replenish-Rate")).isEqualTo("1");
        assertThat(first429.getResponseHeaders().getFirst("X-RateLimit-Requested-Tokens")).isEqualTo("1");
        // uniform JSON error body (added by the gateway; the rate limiter itself sends none)
        assertThat(first429.getResponseHeaders().getContentType()).hasToString("application/json");
        assertThat(new String(first429.getResponseBody(), java.nio.charset.StandardCharsets.UTF_8))
                .contains("\"status\":429", "\"code\":\"TOO_MANY_REQUESTS\"", "\"path\":\"/oauth2/token\"",
                        "\"correlation_id\":", "\"details\":[]");
    }

    @Test
    void rateLimitedRequestsReachNeitherBackendNorBreaker() {
        List<EntityExchangeResult<byte[]>> results = postTokens(13, null);
        long allowed = results.stream().filter(r -> r.getStatus() == HttpStatus.OK).count();
        assertThat(allowed).isLessThan(13);

        IDENTITY.verify((int) allowed, postRequestedFor(urlEqualTo(TOKEN)));
        assertThat(breaker.getMetrics().getNumberOfSuccessfulCalls()).isEqualTo((int) allowed);
        assertThat(breaker.getMetrics().getNumberOfFailedCalls()).isZero();
        assertThat(breaker.getMetrics().getNumberOfNotPermittedCalls()).isZero();
    }

    @Test
    void forgedXForwardedForDoesNotChangeTheKey() {
        // Every request claims a different client IP; with RATE_LIMIT_TRUSTED_PROXIES=0 the header
        // is ignored and all of them share the bucket of the real peer (127.0.0.1).
        List<EntityExchangeResult<byte[]>> results = postTokens(13, "random");

        assertThat(results.subList(0, 10)).allSatisfy(r -> assertThat(r.getStatus()).isEqualTo(HttpStatus.OK));
        assertThat(results.stream().filter(r -> r.getStatus() == HttpStatus.TOO_MANY_REQUESTS).count())
                .isGreaterThanOrEqualTo(2);
    }

    @Test
    void differentSubjectsHaveIndependentBuckets() {
        for (int i = 0; i < 3; i++) {
            mockClient.mutateWith(mockJwt().jwt(j -> j.subject("alice"))).get().uri(PING).exchange()
                    .expectStatus().isOk();
        }
        mockClient.mutateWith(mockJwt().jwt(j -> j.subject("alice"))).get().uri(PING).exchange()
                .expectStatus().isEqualTo(HttpStatus.TOO_MANY_REQUESTS);

        mockClient.mutateWith(mockJwt().jwt(j -> j.subject("bob"))).get().uri(PING).exchange()
                .expectStatus().isOk()
                .expectHeader().valueEquals("X-RateLimit-Remaining", "2");
    }

    @Test
    void retriedRequestConsumesOnlyOneToken() {
        IDENTITY.stubFor(get(urlEqualTo(PING)).inScenario("flaky").whenScenarioStateIs(STARTED)
                .willReturn(aResponse().withStatus(503)).willSetStateTo("second"));
        IDENTITY.stubFor(get(urlEqualTo(PING)).inScenario("flaky").whenScenarioStateIs("second")
                .willReturn(aResponse().withStatus(503)).willSetStateTo("third"));
        IDENTITY.stubFor(get(urlEqualTo(PING)).inScenario("flaky").whenScenarioStateIs("third")
                .willReturn(aResponse().withStatus(200).withBody("{}")));

        mockClient.mutateWith(mockJwt().jwt(j -> j.subject("carol"))).get().uri(PING).exchange()
                .expectStatus().isOk()
                .expectHeader().valueEquals("X-RateLimit-Remaining", "2");   // burst 3 - 1

        IDENTITY.verify(3, getRequestedFor(urlEqualTo(PING)));
    }

    @Test
    void healthShowsRedisAndBreakerOnlyToAuthorizedCallers() {
        mockClient.mutateWith(mockJwt()).get().uri("/actuator/health").exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.components.redis.status").isEqualTo("UP")
                .jsonPath("$.components.circuitBreakers.details['ms-identite-ins'].details.state").isEqualTo("CLOSED");

        client.get().uri("/actuator/health").exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.status").isEqualTo("UP")
                .jsonPath("$.components").doesNotExist();
    }

    // ------------------------------------------------------------------ helpers

    private List<EntityExchangeResult<byte[]>> postTokens(int count, String forgedForwardedFor) {
        List<EntityExchangeResult<byte[]>> results = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            WebTestClient.RequestHeadersSpec<?> request = client.post().uri(TOKEN).bodyValue("grant_type=client_credentials");
            if (forgedForwardedFor != null) {
                request = request.header("X-Forwarded-For", "203.0.113." + (i + 1) + ", " + UUID.randomUUID().hashCode());
            }
            results.add(request.exchange().expectBody().returnResult());
        }
        return results;
    }

    private void deleteRateLimitKeys() {
        redis.scan(ScanOptions.scanOptions().match("request_rate_limiter.*").build())
                .flatMap(redis::delete)
                .blockLast();
    }
}
