package com.g1.msidentiteins.security;

import com.g1.msidentiteins.config.IdentityProperties;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.util.StringUtils;

import java.io.InputStream;
import java.security.Key;
import java.security.KeyStore;
import java.security.cert.Certificate;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * Resolves the RSA key used to sign JWTs.
 * <ol>
 *     <li>A PKCS12 keystore configured via {@code JWT_KEYSTORE_PATH} (required outside dev).</li>
 *     <li>Dev only ({@code identity.jwt.allow-generated-key=true}): an ephemeral in-memory key.</li>
 *     <li>Otherwise: fail fast.</li>
 * </ol>
 * A {@code kid} is always set.
 */
public final class SigningKeys {

    private static final Logger log = LoggerFactory.getLogger(SigningKeys.class);

    private SigningKeys() {
    }

    public static RSAKey resolve(IdentityProperties.Jwt config, ResourceLoader resourceLoader) {
        if (StringUtils.hasText(config.keystorePath())) {
            RSAKey key = loadFromKeystore(config, resourceLoader);
            log.info("Loaded JWT signing key from keystore (kid={})", key.getKeyID());
            return key;
        }
        if (config.allowGeneratedKey()) {
            RSAKey key = generate();
            log.warn("No JWT keystore configured: generated an EPHEMERAL RSA signing key (kid={}). "
                    + "Tokens become invalid on restart and are not valid across replicas. "
                    + "Development use only; set JWT_KEYSTORE_PATH for any shared environment.", key.getKeyID());
            return key;
        }
        throw new IllegalStateException("No JWT signing key configured. Set JWT_KEYSTORE_PATH, "
                + "JWT_KEYSTORE_PASSWORD (and optionally JWT_KEY_ALIAS, JWT_KEY_ID), "
                + "or run with the 'dev' profile to use an ephemeral development key.");
    }

    static RSAKey loadFromKeystore(IdentityProperties.Jwt config, ResourceLoader resourceLoader) {
        if (!StringUtils.hasText(config.keystorePassword())) {
            throw new IllegalStateException("JWT_KEYSTORE_PASSWORD must be set when JWT_KEYSTORE_PATH is configured");
        }
        char[] password = config.keystorePassword().toCharArray();
        Resource resource = resourceLoader.getResource(config.keystorePath());
        try (InputStream in = resource.getInputStream()) {
            KeyStore keyStore = KeyStore.getInstance("PKCS12");
            keyStore.load(in, password);

            String alias = StringUtils.hasText(config.keyAlias()) ? config.keyAlias() : singleKeyAlias(keyStore);
            Key privateKey = keyStore.getKey(alias, password);
            Certificate certificate = keyStore.getCertificate(alias);
            if (!(privateKey instanceof RSAPrivateKey rsaPrivateKey) || certificate == null
                    || !(certificate.getPublicKey() instanceof RSAPublicKey rsaPublicKey)) {
                throw new IllegalStateException("Keystore entry '" + alias + "' is not an RSA key pair");
            }

            RSAKey withoutId = new RSAKey.Builder(rsaPublicKey).privateKey(rsaPrivateKey).build();
            String keyId = StringUtils.hasText(config.keyId())
                    ? config.keyId()
                    : withoutId.computeThumbprint().toString();
            return new RSAKey.Builder(rsaPublicKey)
                    .privateKey(rsaPrivateKey)
                    .keyID(keyId)
                    .keyUse(KeyUse.SIGNATURE)
                    .algorithm(JWSAlgorithm.RS256)
                    .build();
        } catch (IllegalStateException e) {
            throw e;
        } catch (Exception e) {
            // The message never includes the password.
            throw new IllegalStateException("Cannot load JWT signing key from keystore '"
                    + config.keystorePath() + "': " + e.getMessage(), e);
        }
    }

    static RSAKey generate() {
        try {
            return new RSAKeyGenerator(2048)
                    .keyID("dev-" + UUID.randomUUID())
                    .keyUse(KeyUse.SIGNATURE)
                    .algorithm(JWSAlgorithm.RS256)
                    .generate();
        } catch (JOSEException e) {
            throw new IllegalStateException("Cannot generate RSA key", e);
        }
    }

    private static String singleKeyAlias(KeyStore keyStore) throws Exception {
        List<String> keyAliases = new ArrayList<>();
        for (String alias : Collections.list(keyStore.aliases())) {
            if (keyStore.isKeyEntry(alias)) {
                keyAliases.add(alias);
            }
        }
        if (keyAliases.size() != 1) {
            throw new IllegalStateException("Keystore contains " + keyAliases.size()
                    + " key entries; set JWT_KEY_ALIAS to choose one");
        }
        return keyAliases.get(0);
    }
}
