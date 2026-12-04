package com.g4.msmdpclinique.service;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class AuthenticatedUserTest {

    private static Jwt.Builder jwt() {
        return Jwt.withTokenValue("t").header("alg", "RS256").subject("someone@example.ma");
    }

    @Test
    void doctorIsIdentifiedByInpe() {
        AuthenticatedUser user = AuthenticatedUser.from(
                jwt().claim("uid", "7").claim("inpe", "INPE000000007").claim("roles", List.of("MEDECIN")).build(),
                "10.0.0.1");

        assertThat(user).isEqualTo(
                new AuthenticatedUser("human", "INPE000000007", List.of("MEDECIN"), "10.0.0.1"));
    }

    @Test
    void receptionistWithoutInpeIsIdentifiedByUid() {
        AuthenticatedUser user = AuthenticatedUser.from(
                jwt().claim("uid", "42").claim("roles", List.of("RECEPTIONNISTE")).build(), "10.0.0.1");

        assertThat(user.identity()).isEqualTo("uid:42");
        assertThat(user.matrixRoles()).containsExactly("RECEPTIONNISTE");
    }

    @Test
    void malformedInpeIsNotRecordedAsAnInpe() {
        AuthenticatedUser user = AuthenticatedUser.from(
                jwt().claim("uid", "7").claim("inpe", "INPE-000007").build(), "10.0.0.1");

        assertThat(user.identity()).isEqualTo("uid:7");
    }

    @Test
    void machineTokenIsASystemWithNoRole() {
        AuthenticatedUser user = AuthenticatedUser.from(jwt().subject("platform-dev-client").build(), "10.0.0.1");

        assertThat(user.type()).isEqualTo("system");
        assertThat(user.identity()).isEqualTo("platform-dev-client");
        assertThat(user.firstRole()).isNull();
    }
}
