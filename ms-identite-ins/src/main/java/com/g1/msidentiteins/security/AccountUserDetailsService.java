package com.g1.msidentiteins.security;

import com.g1.msidentiteins.entity.Role;
import com.g1.msidentiteins.entity.StatutCompte;
import com.g1.msidentiteins.entity.User;
import com.g1.msidentiteins.repository.UserRepository;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

/**
 * E-mail + password login, for {@link Role#SUPER_ADMIN} accounts only (everyone else logs in with
 * CIN + one-time password, see {@code OtpAuthenticationProvider}): the username is the account
 * e-mail (case-insensitive), the password is checked against {@code password_hash}, the account must
 * be ACTIF. Any other account answers "unknown" (same as a wrong e-mail: no account enumeration).
 * <p>
 * The principal is Spring's standard {@code User} on purpose ({@link #principal}): it is serializable
 * by Spring Session (JDBC) and allow-listed by Spring Authorization Server's JSON serialization of
 * authorizations. Its authorities are {@code ROLE_<role>} for every role of the account, which
 * {@link AccessTokenCustomizer} turns into the token's {@code roles} claim.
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
                .filter(user -> user.hasRole(Role.SUPER_ADMIN) && user.getPasswordHash() != null)
                .orElseThrow(() -> new UsernameNotFoundException("Compte inconnu"));
        return principal(account, account.getPasswordHash());
    }

    /** The session principal of an account: username = e-mail (the token's {@code sub}), one authority per role. */
    static UserDetails principal(User account, String passwordHash) {
        return org.springframework.security.core.userdetails.User.withUsername(account.getEmail())
                .password(passwordHash == null ? "" : passwordHash)
                .authorities(account.rolesInOrder().stream()
                        .map(role -> PlatformRoles.AUTHORITY_PREFIX + role.name())
                        .toArray(String[]::new))
                .disabled(account.getStatutCompte() != StatutCompte.ACTIF)
                .build();
    }
}
