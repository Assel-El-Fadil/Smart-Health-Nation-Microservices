package com.g1.msidentiteins.security;

import com.g1.msidentiteins.repository.UserRepository;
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
     * secrets and user passwords.
     */
    @Bean
    PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }

    /**
     * Login with the e-mail and password of an ACTIF account from {@code users}
     * (see {@link AccountUserDetailsService}).
     */
    @Bean
    UserDetailsService userDetailsService(UserRepository users) {
        return new AccountUserDetailsService(users);
    }
}
