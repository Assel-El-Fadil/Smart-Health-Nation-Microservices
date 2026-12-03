package com.g1.apigateway.resilience;

import com.g1.apigateway.support.TestRedis;
import com.github.tomakehurst.wiremock.WireMockServer;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.AutoConfigureWebTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;

import java.time.Duration;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * The breaker's TimeLimiter on its own: here the per-route response timeout (5 s) is deliberately
 * LONGER than the TimeLimiter (500 ms), so only the TimeLimiter can end a slow call.
 * (In the real configuration the TimeLimiter is the outer backstop; see the alignment formula.)
 */
@SpringBootTest(properties = {
        "IDENTITY_RESPONSE_TIMEOUT_MS=5000",
        "CB_TIMEOUT_DURATION=500ms"
})
@AutoConfigureWebTestClient
@ActiveProfiles("test")
class TimeLimiterIntegrationTest {

    private static final WireMockServer IDENTITY = new WireMockServer(wireMockConfig().dynamicPort());

    static {
        IDENTITY.start();
    }

    @Autowired
    private WebTestClient client;

    @Autowired
    private CircuitBreakerRegistry registry;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("IDENTITY_SERVICE_URI", IDENTITY::baseUrl);
        TestRedis.register(registry);
    }

    @AfterAll
    static void stop() {
        IDENTITY.stop();
    }

    @Test
    void slowResponseExceedingTimeLimiterResultsInFallbackAndCountsAsFailure() {
        CircuitBreaker breaker = registry.circuitBreaker("ms-identite-ins");
        breaker.reset();
        IDENTITY.stubFor(post(urlEqualTo("/oauth2/token"))
                .willReturn(aResponse().withStatus(200).withFixedDelay(3000)));

        long start = System.nanoTime();
        client.post().uri("/oauth2/token").exchange()
                .expectStatus().isEqualTo(HttpStatus.SERVICE_UNAVAILABLE)
                .expectHeader().contentType(MediaType.APPLICATION_JSON)
                .expectBody().jsonPath("$.code").isEqualTo("SERVICE_UNAVAILABLE");
        Duration elapsed = Duration.ofNanos(System.nanoTime() - start);

        assertThat(elapsed).isLessThan(Duration.ofMillis(2500));       // cut at ~500 ms, not after 3 s
        IDENTITY.verify(1, postRequestedFor(urlEqualTo("/oauth2/token")));  // token endpoint: no retry
        assertThat(breaker.getMetrics().getNumberOfFailedCalls()).isEqualTo(1);
    }
}
