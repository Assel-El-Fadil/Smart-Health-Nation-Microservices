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

class AccountUserDetailsServiceTest {

    private final UserRepository users = mock(UserRepository.class);
    private final AccountUserDetailsService service = new AccountUserDetailsService(users);

    @Test
    void activeAccountGetsItsRoleAsAuthorityAndItsHash() {
        when(users.findByEmailIgnoreCase("dr@example.ma")).thenReturn(Optional.of(account(StatutCompte.ACTIF)));

        UserDetails details = service.loadUserByUsername("  Dr@Example.MA ");

        assertThat(details.getUsername()).isEqualTo("dr@example.ma");
        assertThat(details.getPassword()).isEqualTo("{bcrypt}hash");
        assertThat(details.getAuthorities()).extracting(GrantedAuthority::getAuthority).containsExactly("ROLE_MEDECIN");
        assertThat(details.isEnabled()).isTrue();
    }

    @Test
    void inactiveAccountIsDisabled() {
        when(users.findByEmailIgnoreCase("dr@example.ma")).thenReturn(Optional.of(account(StatutCompte.INACTIF)));

        assertThat(service.loadUserByUsername("dr@example.ma").isEnabled()).isFalse();
    }

    @Test
    void unknownEmailIsNotFound() {
        when(users.findByEmailIgnoreCase("nobody@example.ma")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.loadUserByUsername("nobody@example.ma"))
                .isInstanceOf(UsernameNotFoundException.class);
    }

    private static User account(StatutCompte statut) {
        User user = new User();
        user.setId(3L);
        user.setEmail("dr@example.ma");
        user.setPasswordHash("{bcrypt}hash");
        user.setRole(Role.MEDECIN);
        user.setStatutCompte(statut);
        return user;
    }
}
