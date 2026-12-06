package com.g1.apigateway.resilience;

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
import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.mockJwt;

/**
 * Resilience4j circuit breaker, timeout, fallback, and GET-only retry behaviour on the G1
 * business routes ({@code ms-facturation-amo} and {@code ms-ia-fraude}), using WireMock stubs.
 */
@SpringBootTest(properties = {"management.health.redis.enabled=false"})
@AutoConfigureWebTestClient
@ActiveProfiles("test")
class G1BusinessRoutesResilienceIntegrationTest {

    private static final String FSE_GET = "/api/v1/fse/sample";
    private static final String FSE_POST = "/api/v1/fse/pharmacy";
    private static final String FRAUDE_GET = "/api/v1/fraude/status";
    private static final String SCORER_POST = "/api/v1/fraud/analyze";
    private static final String FRAUDE_POST = "/api/v1/fraude/analyze";

    private static final WireMockServer FACTURATION = startWireMock();
    private static final WireMockServer FRAUDE = startWireMock();

    @Autowired
    private WebTestClient client;

    @Autowired
    private CircuitBreakerRegistry registry;

    private CircuitBreaker facturationBreaker;
    private CircuitBreaker fraudeBreaker;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("FACTURATION_SERVICE_URI", FACTURATION::baseUrl);
        registry.add("FRAUDE_SERVICE_URI", FRAUDE::baseUrl);
    }

    @AfterAll
    static void stop() {
        FACTURATION.stop();
        FRAUDE.stop();
    }

    @BeforeEach
    void reset() {
        FACTURATION.resetAll();
        FRAUDE.resetAll();
        facturationBreaker = registry.circuitBreaker("ms-facturation-amo");
        fraudeBreaker = registry.circuitBreaker("ms-ia-fraude");
        facturationBreaker.reset();
        fraudeBreaker.reset();
    }

    @Test
    void facturationBreakerOpensOnDownstream500AndAnswers503FallbackFast() {
        FACTURATION.stubFor(get(urlEqualTo(FSE_GET)).willReturn(aResponse().withStatus(500)));

        for (int i = 0; i < 4; i++) {
            expectFallback(
                    client.mutateWith(mockJwt()).get().uri(FSE_GET).exchange(),
                    "ms-facturation-amo",
                    FSE_GET);
        }
        assertThat(facturationBreaker.getState()).isEqualTo(CircuitBreaker.State.OPEN);
        int callsBeforeOpen = FACTURATION.countRequestsMatching(getRequestedFor(urlEqualTo(FSE_GET)).build()).getCount();
        assertThat(callsBeforeOpen).isGreaterThanOrEqualTo(4);

        for (int i = 0; i < 3; i++) {
            expectFallback(
                    client.mutateWith(mockJwt()).get().uri(FSE_GET).exchange(),
                    "ms-facturation-amo",
                    FSE_GET);
        }
        FACTURATION.verify(callsBeforeOpen, getRequestedFor(urlEqualTo(FSE_GET)));
    }

    @Test
    void facturationGetIsRetriedOn503AndPostIsNeverRetried() {
        FACTURATION.stubFor(get(urlEqualTo(FSE_GET)).inScenario("fse-flaky").whenScenarioStateIs(STARTED)
                .willReturn(aResponse().withStatus(503)).willSetStateTo("second"));
        FACTURATION.stubFor(get(urlEqualTo(FSE_GET)).inScenario("fse-flaky").whenScenarioStateIs("second")
                .willReturn(aResponse().withStatus(503)).willSetStateTo("third"));
        FACTURATION.stubFor(get(urlEqualTo(FSE_GET)).inScenario("fse-flaky").whenScenarioStateIs("third")
                .willReturn(aResponse().withStatus(200).withHeader("Content-Type", "application/json")
                        .withBody("{\"status\":\"ok\"}")));

        client.mutateWith(mockJwt()).get().uri(FSE_GET).exchange()
                .expectStatus().isOk()
                .expectBody().jsonPath("$.status").isEqualTo("ok");
        FACTURATION.verify(3, getRequestedFor(urlEqualTo(FSE_GET)));
        assertThat(facturationBreaker.getMetrics().getNumberOfBufferedCalls()).isEqualTo(1);
        assertThat(facturationBreaker.getMetrics().getNumberOfSuccessfulCalls()).isEqualTo(1);

        FACTURATION.stubFor(post(urlEqualTo(FSE_POST)).willReturn(aResponse().withStatus(503)));
        expectFallback(
                client.mutateWith(mockJwt()).post().uri(FSE_POST).exchange(),
                "ms-facturation-amo",
                FSE_POST);
        FACTURATION.verify(1, postRequestedFor(urlEqualTo(FSE_POST)));
    }

    @Test
    void facturationSlowGetTimesOutRetriesAndFallsBackWithinTimeLimiter() {
        FACTURATION.stubFor(get(urlEqualTo(FSE_GET)).willReturn(aResponse().withStatus(200).withFixedDelay(2500)));

        long start = System.nanoTime();
        expectFallback(
                client.mutateWith(mockJwt()).get().uri(FSE_GET).exchange(),
                "ms-facturation-amo",
                FSE_GET);
        Duration elapsed = Duration.ofNanos(System.nanoTime() - start);

        FACTURATION.verify(3, getRequestedFor(urlEqualTo(FSE_GET)));
        assertThat(elapsed).isLessThan(Duration.ofMillis(4000));
        assertThat(facturationBreaker.getMetrics().getNumberOfFailedCalls()).isEqualTo(1);
    }

    @Test
    void fraudeBreakerOpensOnDownstream500AndPostIsNeverRetried() {
        FRAUDE.stubFor(post(urlEqualTo(SCORER_POST)).willReturn(aResponse().withStatus(500)));

        for (int i = 0; i < 4; i++) {
            expectFallback(
                    client.mutateWith(mockJwt()).post().uri(FRAUDE_POST).exchange(),
                    "ms-ia-fraude",
                    FRAUDE_POST);
        }
        assertThat(fraudeBreaker.getState()).isEqualTo(CircuitBreaker.State.OPEN);
        FRAUDE.verify(4, postRequestedFor(urlEqualTo(SCORER_POST)));

        expectFallback(
                client.mutateWith(mockJwt()).get().uri(FRAUDE_GET).exchange(),
                "ms-ia-fraude",
                FRAUDE_GET);
        FRAUDE.verify(0, getRequestedFor(urlEqualTo("/api/v1/fraud/status")));

        // Non-idempotent POST on 503 is never retried when breaker is closed.
        fraudeBreaker.reset();
        FRAUDE.stubFor(post(urlEqualTo(SCORER_POST)).willReturn(aResponse().withStatus(503)));
        expectFallback(
                client.mutateWith(mockJwt()).post().uri(FRAUDE_POST).exchange(),
                "ms-ia-fraude",
                FRAUDE_POST);
        FRAUDE.verify(5, postRequestedFor(urlEqualTo(SCORER_POST)));
    }

    @Test
    void openBusinessBreakerShowsInHealthDetailsWithoutFailingGateway() {
        facturationBreaker.transitionToOpenState();

        client.mutateWith(mockJwt()).get().uri("/actuator/health").exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.status").isEqualTo("UP")
                .jsonPath("$.components.circuitBreakers.details['ms-facturation-amo'].status").isEqualTo("CIRCUIT_OPEN")
                .jsonPath("$.components.circuitBreakers.details['ms-ia-fraude'].status").isEqualTo("UP");
    }

    private static void expectFallback(WebTestClient.ResponseSpec response, String service, String originalPath) {
        response.expectStatus().isEqualTo(HttpStatus.SERVICE_UNAVAILABLE)
                .expectHeader().contentType(MediaType.APPLICATION_JSON)
                .expectHeader().valueEquals(HttpHeaders.RETRY_AFTER, "2")
                .expectBody()
                .jsonPath("$.status").isEqualTo(503)
                .jsonPath("$.error").isEqualTo("Service Unavailable")
                .jsonPath("$.code").isEqualTo("SERVICE_UNAVAILABLE")
                .jsonPath("$.message").value(message -> assertThat((String) message).contains(service))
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
