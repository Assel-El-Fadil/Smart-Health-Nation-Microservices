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
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;

import java.io.IOException;
import java.net.ServerSocket;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Retries go back through the load balancer. Three instances of ms-identite-ins via
 * {@code lb://} (simple discovery instead of Eureka):
 * <ul>
 *     <li>a dead instance (closed port: connection refused - like an instance Eureka still lists
 *     after it died),</li>
 *     <li>an instance answering 503,</li>
 *     <li>a healthy instance.</li>
 * </ul>
 * Round-robin moves to the next instance on every pick, so with 2 retries every request reaches
 * the healthy instance. If retries re-used the same instance (or connection errors were not
 * retried), some requests would end in the 503 fallback.
 */
@SpringBootTest
@AutoConfigureWebTestClient
@ActiveProfiles("test")
class RetryLoadBalancerIntegrationTest {

    private static final String DISCOVERY = "/.well-known/openid-configuration";
    private static final WireMockServer UNAVAILABLE = start();
    private static final WireMockServer HEALTHY = start();
    private static final int DEAD_PORT = freePort();

    @Autowired
    private WebTestClient client;

    @Autowired
    private CircuitBreakerRegistry registry;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("IDENTITY_SERVICE_URI", () -> "lb://ms-identite-ins");
        registry.add("spring.cloud.discovery.client.simple.instances.ms-identite-ins[0].uri",
                () -> "http://localhost:" + DEAD_PORT);
        registry.add("spring.cloud.discovery.client.simple.instances.ms-identite-ins[1].uri", UNAVAILABLE::baseUrl);
        registry.add("spring.cloud.discovery.client.simple.instances.ms-identite-ins[2].uri", HEALTHY::baseUrl);
        TestRedis.register(registry);
    }

    @AfterAll
    static void stop() {
        UNAVAILABLE.stop();
        HEALTHY.stop();
    }

    @Test
    void retriedRequestsReachADifferentInstance() {
        UNAVAILABLE.stubFor(get(urlEqualTo(DISCOVERY)).willReturn(aResponse().withStatus(503)));
        HEALTHY.stubFor(get(urlEqualTo(DISCOVERY)).willReturn(aResponse().withStatus(200).withBody("{}")));
        CircuitBreaker breaker = registry.circuitBreaker("ms-identite-ins");
        breaker.reset();

        int requests = 4;
        for (int i = 0; i < requests; i++) {
            client.get().uri(DISCOVERY).exchange().expectStatus().isOk();
        }

        // Every request ended on the healthy instance ...
        HEALTHY.verify(requests, getRequestedFor(urlEqualTo(DISCOVERY)));
        // ... after first hitting the dead and/or the 503 instance and being retried elsewhere.
        assertThat(UNAVAILABLE.countRequestsMatching(getRequestedFor(urlEqualTo(DISCOVERY)).build()).getCount())
                .isGreaterThanOrEqualTo(1);
        // Retries are invisible to the breaker: 4 requests = 4 successful calls.
        assertThat(breaker.getMetrics().getNumberOfSuccessfulCalls()).isEqualTo(requests);
        assertThat(breaker.getMetrics().getNumberOfFailedCalls()).isZero();
    }

    private static WireMockServer start() {
        WireMockServer server = new WireMockServer(wireMockConfig().dynamicPort());
        server.start();
        return server;
    }

    private static int freePort() {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();   // closed again: nothing listens there
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
