package com.g1.msidentiteins.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Filter chain 3 (fallback): form login for the browser-based authorization-code flow,
 * public health/info probes and error page. Also defines the shared {@link PasswordEncoder}.
 */
@Configuration(proxyBeanMethods = false)
public class DefaultSecurityConfig {

    @Bean
    @Order(3)
    SecurityFilterChain defaultSecurityFilterChain(HttpSecurity http) throws Exception {
        http
                .authorizeHttpRequests(authorize -> authorize
                        .requestMatchers("/actuator/health", "/actuator/health/**", "/actuator/info", "/health", "/error")
                        .permitAll()
                        .anyRequest().authenticated())
                .formLogin(Customizer.withDefaults());
        return http.build();
    }

    /**
     * Delegating encoder: stored hashes carry an {@code {id}} prefix ({@code {bcrypt}} by default),
     * so Argon2id can be adopted later without migrating existing hashes. Used for client
     * secrets now and for user passwords once the account domain exists.
     */
    @Bean
    PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }

    /**
     * TODO(account-domain): EXTENSION POINT. Replace this bean with a {@code UserDetailsService}
     *  backed by the account domain (user/role/permission entities, Flyway migrations V3+).
     *  Until then no user can log in; use the client_credentials grant to exercise the stack.
     *  This placeholder also stops Spring Boot from creating its default in-memory user.
     */
    @Bean
    UserDetailsService userDetailsService() {
        return new NoUsersYetUserDetailsService();
    }
}
