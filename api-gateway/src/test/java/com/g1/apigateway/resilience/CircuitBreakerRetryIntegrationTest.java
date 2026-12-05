package com.g1.apigateway.resilience;

import com.g1.apigateway.support.TestRedis;
import com.github.tomakehurst.wiremock.WireMockServer;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.AutoConfigureWebTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;

import java.time.Duration;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static com.github.tomakehurst.wiremock.stubbing.Scenario.STARTED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.mockJwt;

/**
 * Circuit breaker + retry on the identity routes, with WireMock as ms-identite-ins.
 * Test profile: breaker window 4 / min calls 4, open state 2 s, response timeout 1 s,
 * TimeLimiter 4 s, rate limits high enough not to interfere.
 */
@SpringBootTest
@AutoConfigureWebTestClient
@ActiveProfiles("test")
class CircuitBreakerRetryIntegrationTest {

    private static final String DISCOVERY = "/.well-known/openid-configuration";
    private static final String PING = "/api/v1/ins/ping";
    private static final String TOKEN = "/oauth2/token";

    private static final WireMockServer IDENTITY = startWireMock();

    @Autowired
    private WebTestClient client;

    @Autowired
    private CircuitBreakerRegistry registry;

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
    void reset() {
        IDENTITY.resetAll();
        breaker = registry.circuitBreaker("ms-identite-ins");
        breaker.reset();
    }

    // ------------------------------------------------------------------ circuit breaker

    @Test
    void breakerConfigComesFromApplicationYml() {
        assertThat(breaker.getCircuitBreakerConfig().getSlidingWindowSize()).isEqualTo(4);
        assertThat(breaker.getCircuitBreakerConfig().getMinimumNumberOfCalls()).isEqualTo(4);
        assertThat(breaker.getCircuitBreakerConfig().getFailureRateThreshold()).isEqualTo(50f);
    }

    @Test
    void breakerOpensAfterDownstream5xxAndThenFailsFastWithoutCallingBackend() {
        IDENTITY.stubFor(get(urlEqualTo(DISCOVERY)).willReturn(aResponse().withStatus(500)));

        // 500 is a failure (statusCodes) -> fallback, and is not retried (series empty).
        for (int i = 0; i < 4; i++) {
            expectFallback(client.get().uri(DISCOVERY).exchange(), DISCOVERY);
        }
        assertThat(breaker.getState()).isEqualTo(CircuitBreaker.State.OPEN);
        // >= 4: on a cold JVM the very first request can exceed the test response timeout
        // and be retried once (correct behaviour), so count from the moment the breaker opened.
        int callsBeforeOpen = IDENTITY.countRequestsMatching(getRequestedFor(urlEqualTo(DISCOVERY)).build()).getCount();
        assertThat(callsBeforeOpen).isGreaterThanOrEqualTo(4);

        // Open: answered by the fallback immediately; the backend is not called any more.
        for (int i = 0; i < 3; i++) {
            expectFallback(client.get().uri(DISCOVERY).exchange(), DISCOVERY);
        }
        IDENTITY.verify(callsBeforeOpen, getRequestedFor(urlEqualTo(DISCOVERY)));
        assertThat(breaker.getState()).isEqualTo(CircuitBreaker.State.OPEN);
    }

    @Test
    void fallbackForwardWorksForUnauthenticatedCallerOnPublicRoute() {
        // The forward to /fallback/** must not be blocked by security (no 401 instead of 503).
        breaker.transitionToOpenState();

        expectFallback(client.get().uri(DISCOVERY).exchange(), DISCOVERY);
        IDENTITY.verify(0, getRequestedFor(urlEqualTo(DISCOVERY)));
    }

    @Test
    void fallbackBodyLeaksNoInternals() {
        breaker.transitionToOpenState();

        String body = client.mutateWith(mockJwt()).get().uri(PING).exchange()
                .expectStatus().isEqualTo(HttpStatus.SERVICE_UNAVAILABLE)
                .expectBody(String.class).returnResult().getResponseBody();

        assertThat(body).doesNotContainIgnoringCase("exception")
                .doesNotContain("localhost").doesNotContain("127.0.0.1").doesNotContain("at com.");
    }

    @Test
    void clientErrorsPassThroughAndDoNotCountAsFailures() {
        IDENTITY.stubFor(get(urlEqualTo(PING)).willReturn(aResponse().withStatus(401)));
        IDENTITY.stubFor(post(urlEqualTo(TOKEN)).willReturn(aResponse().withStatus(400)
                .withHeader("Content-Type", "application/json").withBody("{\"error\":\"invalid_request\"}")));

        for (int i = 0; i < 3; i++) {
            client.mutateWith(mockJwt()).get().uri(PING).exchange().expectStatus().isUnauthorized();
            client.post().uri(TOKEN).exchange().expectStatus().isBadRequest()
                    .expectBody().jsonPath("$.error").isEqualTo("invalid_request");
        }

        assertThat(breaker.getState()).isEqualTo(CircuitBreaker.State.CLOSED);
        assertThat(breaker.getMetrics().getNumberOfFailedCalls()).isZero();
        // window holds the last 4 calls (test profile): all of them recorded as successes
        assertThat(breaker.getMetrics().getNumberOfSuccessfulCalls()).isEqualTo(4);
    }

    @Test
    void slowResponsesAreCutByResponseTimeoutRetriedThenFallBackWithinTimeLimiter() {
        IDENTITY.stubFor(get(urlEqualTo(DISCOVERY)).willReturn(aResponse().withStatus(200).withFixedDelay(2500)));

        long start = System.nanoTime();
        expectFallback(client.get().uri(DISCOVERY).exchange(), DISCOVERY);
        Duration elapsed = Duration.ofNanos(System.nanoTime() - start);

        // 3 attempts x 1 s + 300 ms backoff ~ 3.3 s: all retries ran before the 4 s TimeLimiter.
        IDENTITY.verify(3, getRequestedFor(urlEqualTo(DISCOVERY)));
        assertThat(elapsed).isLessThan(Duration.ofMillis(4000));
        assertThat(breaker.getMetrics().getNumberOfFailedCalls()).isEqualTo(1);
    }

    @Test
    void halfOpenTrialCallsSucceedAndBreakerCloses() {
        IDENTITY.stubFor(get(urlEqualTo(DISCOVERY)).willReturn(aResponse().withStatus(500)));
        for (int i = 0; i < 4; i++) {
            client.get().uri(DISCOVERY).exchange().expectStatus().isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        }
        assertThat(breaker.getState()).isEqualTo(CircuitBreaker.State.OPEN);

        IDENTITY.stubFor(get(urlEqualTo(DISCOVERY)).willReturn(aResponse().withStatus(200).withBody("{}")));
        // automaticTransitionFromOpenToHalfOpenEnabled + 2 s open state (test profile)
        await().atMost(Duration.ofSeconds(5))
                .until(() -> breaker.getState() == CircuitBreaker.State.HALF_OPEN);

        for (int i = 0; i < 2; i++) {   // permittedNumberOfCallsInHalfOpenState = 2 (test profile)
            client.get().uri(DISCOVERY).exchange().expectStatus().isOk();
        }
        assertThat(breaker.getState()).isEqualTo(CircuitBreaker.State.CLOSED);
    }

    // ------------------------------------------------------------------ retry

    @Test
    void getIsRetriedOn503AndCountsAsOneBreakerCall() {
        IDENTITY.stubFor(get(urlEqualTo(PING)).inScenario("flaky").whenScenarioStateIs(STARTED)
                .willReturn(aResponse().withStatus(503)).willSetStateTo("second"));
        IDENTITY.stubFor(get(urlEqualTo(PING)).inScenario("flaky").whenScenarioStateIs("second")
                .willReturn(aResponse().withStatus(503)).willSetStateTo("third"));
        IDENTITY.stubFor(get(urlEqualTo(PING)).inScenario("flaky").whenScenarioStateIs("third")
                .willReturn(aResponse().withStatus(200).withHeader("Content-Type", "application/json")
                        .withBody("{\"status\":\"ok\"}")));

        client.mutateWith(mockJwt()).get().uri(PING).exchange()
                .expectStatus().isOk()
                .expectBody().jsonPath("$.status").isEqualTo("ok");

        IDENTITY.verify(3, getRequestedFor(urlEqualTo(PING)));
        // Breaker wraps the retries: one client request = one breaker call.
        assertThat(breaker.getMetrics().getNumberOfBufferedCalls()).isEqualTo(1);
        assertThat(breaker.getMetrics().getNumberOfSuccessfulCalls()).isEqualTo(1);
    }

    @Test
    void generic500IsNotRetried() {
        IDENTITY.stubFor(get(urlEqualTo(PING)).willReturn(aResponse().withStatus(500)));

        client.mutateWith(mockJwt()).get().uri(PING).exchange()
                .expectStatus().isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);

        IDENTITY.verify(1, getRequestedFor(urlEqualTo(PING)));
    }

    @Test
    void tokenEndpointIsNeverRetried() {
        IDENTITY.stubFor(post(urlEqualTo(TOKEN)).willReturn(aResponse().withStatus(503)));

        client.post().uri(TOKEN)
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .bodyValue("grant_type=authorization_code&code=single-use")
                .exchange()
                .expectStatus().isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);

        IDENTITY.verify(1, postRequestedFor(urlEqualTo(TOKEN)));
    }

    @Test
    void postOnRetryingRouteIsNotRetried() {
        IDENTITY.stubFor(post(urlEqualTo(PING)).willReturn(aResponse().withStatus(503)));

        client.mutateWith(mockJwt()).post().uri(PING).exchange()
                .expectStatus().isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);

        IDENTITY.verify(1, postRequestedFor(urlEqualTo(PING)));
    }

    // ------------------------------------------------------------------ direct fallback calls

    @Test
    void directFallbackCallNeedsTokenAndThenOnlyGetsTheSame503() {
        client.get().uri("/fallback/ms-identite-ins").exchange()
                .expectStatus().isUnauthorized()
                .expectBody().jsonPath("$.code").isEqualTo("UNAUTHENTICATED");

        client.mutateWith(mockJwt()).delete().uri("/fallback/ms-identite-ins").exchange()
                .expectStatus().isEqualTo(HttpStatus.SERVICE_UNAVAILABLE)
                .expectHeader().contentType(MediaType.APPLICATION_JSON)
                .expectBody()
                .jsonPath("$.status").isEqualTo(503)
                .jsonPath("$.code").isEqualTo("SERVICE_UNAVAILABLE")
                // only the caller's own request path - nothing about any downstream request
                .jsonPath("$.path").isEqualTo("/fallback/ms-identite-ins");
    }

    // ------------------------------------------------------------------ helpers

    /** The fallback uses the platform's uniform error format. */
    private static void expectFallback(WebTestClient.ResponseSpec response, String originalPath) {
        response.expectStatus().isEqualTo(HttpStatus.SERVICE_UNAVAILABLE)
                .expectHeader().contentType(MediaType.APPLICATION_JSON)
                .expectHeader().valueEquals(HttpHeaders.RETRY_AFTER, "2")   // = open-state wait (test: 2 s)
                .expectBody()
                .jsonPath("$.status").isEqualTo(503)
                .jsonPath("$.error").isEqualTo("Service Unavailable")
                .jsonPath("$.code").isEqualTo("SERVICE_UNAVAILABLE")
                .jsonPath("$.message").value(message -> assertThat((String) message).contains("ms-identite-ins"))
                .jsonPath("$.path").isEqualTo(originalPath)
                .jsonPath("$.timestamp").isNotEmpty()
                .jsonPath("$.correlation_id").isNotEmpty()
                .jsonPath("$.details").isArray();
    }

    private static WireMockServer startWireMock() {
        WireMockServer server = new WireMockServer(wireMockConfig().dynamicPort());
        server.start();
        return server;
    }
}
