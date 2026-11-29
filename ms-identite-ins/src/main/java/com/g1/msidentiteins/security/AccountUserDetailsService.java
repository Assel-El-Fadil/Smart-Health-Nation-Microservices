package com.g1.msidentiteins.security;

import com.g1.msidentiteins.entity.StatutCompte;
import com.g1.msidentiteins.entity.User;
import com.g1.msidentiteins.repository.UserRepository;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

/**
 * Form login against the {@code users} table: the username is the account e-mail (case-insensitive),
 * the password is checked against {@code password_hash} by the application's PasswordEncoder, the
 * account must be ACTIF, and its single role becomes the authority {@code ROLE_<role>}
 * (which {@link AccessTokenCustomizer} turns into the token's {@code roles} claim).
 * <p>
 * The principal is Spring's standard {@code User} on purpose: it is serializable by Spring Session
 * (JDBC) and allow-listed by Spring Authorization Server's JSON serialization of authorizations.
 * Patients are not in {@code users} and cannot log in this way (INS flow, LOT 3).
 */
public class AccountUserDetailsService implements UserDetailsService {

    private final UserRepository users;

    public AccountUserDetailsService(UserRepository users) {
        this.users = users;
    }

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String username) {
        String email = username == null ? "" : username.trim().toLowerCase(Locale.ROOT);
        User account = users.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new UsernameNotFoundException("Compte inconnu"));
        return org.springframework.security.core.userdetails.User.withUsername(account.getEmail())
                .password(account.getPasswordHash())
                .authorities(PlatformRoles.AUTHORITY_PREFIX + account.getRole().name())
                .disabled(account.getStatutCompte() != StatutCompte.ACTIF)
                .build();
    }
}
