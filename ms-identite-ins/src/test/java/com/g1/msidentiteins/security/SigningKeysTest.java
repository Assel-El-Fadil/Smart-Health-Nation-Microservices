package com.g1.msidentiteins.security;

import com.g1.msidentiteins.config.IdentityProperties;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.RSAKey;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.DefaultResourceLoader;
import org.springframework.core.io.ResourceLoader;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Signing-key resolution. Uses src/test/resources/test-signing-keystore.p12
 * (TEST-ONLY key, alias "identity-signing", password "test-only-password").
 */
class SigningKeysTest {

    private static final String KEYSTORE = "classpath:test-signing-keystore.p12";
    private static final String PASSWORD = "test-only-password";

    private final ResourceLoader resourceLoader = new DefaultResourceLoader();

    @Test
    void loadsKeyFromPkcs12KeystoreWithConfiguredKid() {
        RSAKey key = SigningKeys.resolve(
                new IdentityProperties.Jwt(KEYSTORE, PASSWORD, "identity-signing", "signing-2026-01", false),
                resourceLoader);

        assertThat(key.getKeyID()).isEqualTo("signing-2026-01");
        assertThat(key.isPrivate()).isTrue();
        assertThat(key.getKeyUse()).isEqualTo(KeyUse.SIGNATURE);
    }

    @Test
    void defaultsToSingleKeyEntryAndStableThumbprintKid() throws Exception {
        IdentityProperties.Jwt config = new IdentityProperties.Jwt(KEYSTORE, PASSWORD, "", "", false);

        RSAKey first = SigningKeys.resolve(config, resourceLoader);
        RSAKey second = SigningKeys.resolve(config, resourceLoader);

        assertThat(first.getKeyID()).isNotBlank()
                .isEqualTo(first.computeThumbprint().toString())
                .isEqualTo(second.getKeyID());
    }

    @Test
    void failsFastWithoutKeyOutsideDev() {
        assertThatThrownBy(() -> SigningKeys.resolve(
                new IdentityProperties.Jwt("", "", "", "", false), resourceLoader))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("JWT_KEYSTORE_PATH");
    }

    @Test
    void generatesEphemeralKeyOnlyWhenAllowed() {
        RSAKey key = SigningKeys.resolve(new IdentityProperties.Jwt("", "", "", "", true), resourceLoader);

        assertThat(key.getKeyID()).startsWith("dev-");
        assertThat(key.isPrivate()).isTrue();
    }

    @Test
    void wrongPasswordFailsWithoutLeakingIt() {
        assertThatThrownBy(() -> SigningKeys.resolve(
                new IdentityProperties.Jwt(KEYSTORE, "wrong-password", "", "", false), resourceLoader))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Cannot load JWT signing key")
                .hasMessageNotContaining("wrong-password");
    }

    @Test
    void missingPasswordIsRejected() {
        assertThatThrownBy(() -> SigningKeys.resolve(
                new IdentityProperties.Jwt(KEYSTORE, "", "", "", false), resourceLoader))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("JWT_KEYSTORE_PASSWORD");
    }
}
