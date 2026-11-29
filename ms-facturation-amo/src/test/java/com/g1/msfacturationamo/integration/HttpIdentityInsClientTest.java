package com.g1.msfacturationamo.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.g1.msfacturationamo.web.ApiException;
import com.g1.msfacturationamo.web.dto.InsEligibility;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.net.SocketTimeoutException;
import java.util.concurrent.TimeoutException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

/** HTTP adapter mapping and propagation: no real network, no database, no Docker. */
class HttpIdentityInsClientTest {

    private static final String URL = "http://identity/api/v1/ins/INS-TEST-1";

    private MockRestServiceServer server;
    private HttpIdentityInsClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        client = new HttpIdentityInsClient(builder.build(), new ObjectMapper(), "http://identity");
        Jwt jwt = Jwt.withTokenValue("test-token")
                .header("alg", "none")
                .claim("sub", "test-user")
                .build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));
        MDC.put("correlationId", "corr-123");
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
        MDC.clear();
    }

    @Test
    void parsesFlatIdentityCardAndPropagatesBearerAndCorrelation() {
        server.expect(requestTo(URL))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header("Authorization", "Bearer test-token"))
                .andExpect(header("X-Correlation-ID", "corr-123"))
                .andRespond(withSuccess("""
                        {"ins":"INS-TEST-1","statut":"QUALIFIEE","droits_ouverts":true,
                         "organisme_amo":"CNSS","statut_ald":false}
                        """, MediaType.APPLICATION_JSON));

        InsEligibility result = client.verify("INS-TEST-1");

        assertThat(result.ins()).isEqualTo("INS-TEST-1");
        assertThat(result.statut()).isEqualTo("QUALIFIEE");
        assertThat(result.droitsOuverts()).isTrue();
        assertThat(result.organismeAmo()).isEqualTo("CNSS");
        assertThat(result.statutAld()).isFalse();
        server.verify();
    }

    @Test
    void missingCorrelationHeaderIsSentEmpty() {
        MDC.clear();
        server.expect(requestTo(URL))
                .andExpect(header("X-Correlation-ID", ""))
                .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));

        client.verify("INS-TEST-1");

        server.verify();
    }

    @Test
    void upstream404BecomesInsInconnu() {
        server.expect(requestTo(URL)).andRespond(withStatus(HttpStatus.NOT_FOUND));

        assertThatThrownBy(() -> client.verify("INS-TEST-1"))
                .isInstanceOfSatisfying(ApiException.class, error -> {
                    assertThat(error.getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
                    assertThat(error.getCode()).isEqualTo("INS_INCONNU");
                });
    }

    @Test
    void upstream502BecomesServiceIndisponible() {
        server.expect(requestTo(URL)).andRespond(withStatus(HttpStatus.BAD_GATEWAY));

        assertThatThrownBy(() -> client.verify("INS-TEST-1"))
                .isInstanceOfSatisfying(ApiException.class, error -> {
                    assertThat(error.getStatus()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
                    assertThat(error.getCode()).isEqualTo("INS_SERVICE_INDISPONIBLE");
                });
    }

    @Test
    void upstream504ResponseBecomesServiceTimeout() {
        server.expect(requestTo(URL)).andRespond(withStatus(HttpStatus.GATEWAY_TIMEOUT));

        assertThatThrownBy(() -> client.verify("INS-TEST-1"))
                .isInstanceOfSatisfying(ApiException.class, error -> {
                    assertThat(error.getStatus()).isEqualTo(HttpStatus.GATEWAY_TIMEOUT);
                    assertThat(error.getCode()).isEqualTo("INS_SERVICE_TIMEOUT");
                });
    }

    @Test
    void socketReadTimeoutBecomesGatewayTimeout() {
        server.expect(requestTo(URL))
                .andRespond(request -> {
                    throw new ResourceAccessException("read timed out", new SocketTimeoutException());
                });

        assertThatThrownBy(() -> client.verify("INS-TEST-1"))
                .isInstanceOfSatisfying(ApiException.class, error -> {
                    assertThat(error.getStatus()).isEqualTo(HttpStatus.GATEWAY_TIMEOUT);
                    assertThat(error.getCode()).isEqualTo("INS_SERVICE_TIMEOUT");
                });
    }

    @Test
    void clientSideTimeoutBecomesGatewayTimeout() {
        server.expect(requestTo(URL))
                .andRespond(request -> {
                    throw new ResourceAccessException("upstream timeout",
                            new IOException("wrapped", new TimeoutException()));
                });

        assertThatThrownBy(() -> client.verify("INS-TEST-1"))
                .isInstanceOfSatisfying(ApiException.class, error -> {
                    assertThat(error.getStatus()).isEqualTo(HttpStatus.GATEWAY_TIMEOUT);
                    assertThat(error.getCode()).isEqualTo("INS_SERVICE_TIMEOUT");
                });
    }
}
