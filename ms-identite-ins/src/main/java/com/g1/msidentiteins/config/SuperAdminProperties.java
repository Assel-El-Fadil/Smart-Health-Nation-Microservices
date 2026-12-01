package com.g1.msidentiteins.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * First platform administrator ({@code identity.super-admin.*}, env {@code SUPER_ADMIN_*}), created by
 * {@link SuperAdminBootstrap} when no active super admin exists. Email and password: both or neither.
 */
@ConfigurationProperties("identity.super-admin")
public record SuperAdminProperties(
        String email,
        String password,
        @DefaultValue("Administrateur") String nom,
        @DefaultValue("Plateforme") String prenom) {

    boolean configured() {
        return hasText(email) || hasText(password);
    }

    boolean complete() {
        return hasText(email) && hasText(password);
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    @Override
    public String toString() {   // never log the password
        return "SuperAdminProperties[email=" + email + ", nom=" + nom + ", prenom=" + prenom + "]";
    }
}
