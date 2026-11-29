package com.g1.msidentiteins.security;

import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;

/**
 * Enables {@code @PreAuthorize} for the account-management API. The URL rules of the filter
 * chains are unchanged ({@code /api/**} still requires a valid token); method security adds the
 * "who may manage accounts" check on top. Additive: no existing endpoint uses method security.
 */
@Configuration(proxyBeanMethods = false)
@EnableMethodSecurity
public class MethodSecurityConfig {

    /** OAuth2 scope a token must carry to manage accounts (create, read, update, deactivate). */
    public static final String ACCOUNT_MANAGEMENT_SCOPE = "comptes.gestion";

    /** Expression used on the account controllers. */
    public static final String CAN_MANAGE_ACCOUNTS = "hasAuthority('SCOPE_" + ACCOUNT_MANAGEMENT_SCOPE + "')";
}
