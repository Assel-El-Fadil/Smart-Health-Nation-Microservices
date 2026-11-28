package com.g1.apigateway.resilience;

import com.github.tomakehurst.wiremock.WireMockServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.AutoConfigureWebTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;

import java.io.IOException;
import java.net.ServerSocket;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.mockJwt;

/**
 * Redis unreachable (closed port): the limiter FAILS OPEN - requests beyond the burst are still
 * allowed - and the condition is visible as a WARN log and a DOWN redis health component.
 * Needs no Redis/Docker.
 */
@SpringBootTest(properties = {
        "RATE_LIMIT_TOKEN_REPLENISH_RATE=1",
        "RATE_LIMIT_TOKEN_BURST_CAPACITY=10"
})
@AutoConfigureWebTestClient
@ActiveProfiles("test")
@ExtendWith(OutputCaptureExtension.class)
class RateLimiterFailOpenIntegrationTest {

    private static final WireMockServer IDENTITY = new WireMockServer(wireMockConfig().dynamicPort());

    static {
        IDENTITY.start();
    }

    @Autowired
    private WebTestClient client;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("IDENTITY_SERVICE_URI", IDENTITY::baseUrl);
        registry.add("spring.data.redis.host", () -> "localhost");
        registry.add("spring.data.redis.port", RateLimiterFailOpenIntegrationTest::closedPort);
    }

    @AfterAll
    static void stop() {
        IDENTITY.stop();
    }

    @Test
    void requestsPassWhenRedisIsDownAndTheOutageIsVisible(CapturedOutput output) {
        IDENTITY.stubFor(post(urlEqualTo("/oauth2/token")).willReturn(aResponse().withStatus(200).withBody("{}")));

        for (int i = 0; i < 15; i++) {      // more than the burst capacity of 10
            client.post().uri("/oauth2/token").exchange()
                    .expectStatus().isOk()
                    .expectHeader().valueEquals("X-RateLimit-Remaining", "-1");
        }
        IDENTITY.verify(15, postRequestedFor(urlEqualTo("/oauth2/token")));

        // One throttled WARN, not one per request.
        assertThat(output.getOut()).contains("Rate limiter FAILING OPEN");
        assertThat(output.getOut().split("Rate limiter FAILING OPEN", -1).length - 1).isEqualTo(1);

        client.mutateWith(mockJwt()).get().uri("/actuator/health").exchange()
                .expectStatus().isEqualTo(HttpStatus.SERVICE_UNAVAILABLE)
                .expectBody().jsonPath("$.components.redis.status").isEqualTo("DOWN");

        // Kubernetes probes are not affected by Redis.
        client.get().uri("/actuator/health/liveness").exchange().expectStatus().isOk();
        client.get().uri("/actuator/health/readiness").exchange().expectStatus().isOk();
    }

    private static int closedPort() {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
