package com.g1.msidentiteins.security;

import com.g1.msidentiteins.entity.Role;
import com.g1.msidentiteins.entity.StatutCompte;
import com.g1.msidentiteins.entity.User;
import com.g1.msidentiteins.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** E-mail + password login is for SUPER_ADMIN accounts only; everyone else uses CIN + OTP. */
class AccountUserDetailsServiceTest {

    private final UserRepository users = mock(UserRepository.class);
    private final AccountUserDetailsService service = new AccountUserDetailsService(users);

    @Test
    void activeSuperAdminGetsItsRoleAsAuthorityAndItsHash() {
        when(users.findByEmailIgnoreCase("admin@example.ma"))
                .thenReturn(Optional.of(account(Role.SUPER_ADMIN, "{bcrypt}hash", StatutCompte.ACTIF)));

        UserDetails details = service.loadUserByUsername("  Admin@Example.MA ");

        assertThat(details.getUsername()).isEqualTo("admin@example.ma");
        assertThat(details.getPassword()).isEqualTo("{bcrypt}hash");
        assertThat(details.getAuthorities()).extracting(GrantedAuthority::getAuthority).containsExactly("ROLE_SUPER_ADMIN");
        assertThat(details.isEnabled()).isTrue();
    }

    @Test
    void inactiveSuperAdminIsDisabled() {
        when(users.findByEmailIgnoreCase("admin@example.ma"))
                .thenReturn(Optional.of(account(Role.SUPER_ADMIN, "{bcrypt}hash", StatutCompte.INACTIF)));

        assertThat(service.loadUserByUsername("admin@example.ma").isEnabled()).isFalse();
    }

    @Test
    void otherRolesCannotUseThePasswordLoginEvenWithAStoredHash() {
        when(users.findByEmailIgnoreCase("dr@example.ma"))
                .thenReturn(Optional.of(account(Role.MEDECIN, "{bcrypt}hash", StatutCompte.ACTIF)));

        assertThatThrownBy(() -> service.loadUserByUsername("dr@example.ma"))
                .isInstanceOf(UsernameNotFoundException.class);
    }

    @Test
    void superAdminWithoutPasswordCannotLogIn() {
        when(users.findByEmailIgnoreCase("admin@example.ma"))
                .thenReturn(Optional.of(account(Role.SUPER_ADMIN, null, StatutCompte.ACTIF)));

        assertThatThrownBy(() -> service.loadUserByUsername("admin@example.ma"))
                .isInstanceOf(UsernameNotFoundException.class);
    }

    @Test
    void unknownEmailIsNotFound() {
        when(users.findByEmailIgnoreCase("nobody@example.ma")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.loadUserByUsername("nobody@example.ma"))
                .isInstanceOf(UsernameNotFoundException.class);
    }

    @Test
    void principalCarriesEveryRoleOfTheAccountInDeclarationOrder() {
        User user = account(Role.PHARMACIEN, null, StatutCompte.ACTIF);
        user.addRole(Role.MEDECIN);

        UserDetails principal = AccountUserDetailsService.principal(user, null);

        assertThat(principal.getAuthorities()).extracting(GrantedAuthority::getAuthority)
                .containsExactly("ROLE_MEDECIN", "ROLE_PHARMACIEN");
        assertThat(principal.getUsername()).isEqualTo(user.getEmail());
    }

    private static User account(Role role, String passwordHash, StatutCompte statut) {
        User user = new User();
        user.setId(3L);
        user.setEmail(role == Role.SUPER_ADMIN ? "admin@example.ma" : "dr@example.ma");
        user.setPasswordHash(passwordHash);
        user.addRole(role);
        user.setStatutCompte(statut);
        return user;
    }
}
