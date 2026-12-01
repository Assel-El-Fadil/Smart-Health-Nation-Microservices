package com.g1.msidentiteins.service.compte;

import com.g1.msidentiteins.entity.Role;
import com.g1.msidentiteins.entity.StatutCompte;
import com.g1.msidentiteins.entity.User;
import com.g1.msidentiteins.mapper.CompteMapper;
import com.g1.msidentiteins.repository.UserRepository;
import com.g1.msidentiteins.web.BusinessRuleException;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** The one rule specific to super admins: the last active one cannot be deactivated. */
class SuperAdminServiceTest {

    private final UserRepository users = mock(UserRepository.class);
    private final CompteSupport comptes = mock(CompteSupport.class);
    private final SuperAdminService service = new SuperAdminService(comptes, users, mock(CompteMapper.class),
            PasswordEncoderFactories.createDelegatingPasswordEncoder(), new CurrentActor());

    @Test
    void lastActiveSuperAdminCannotBeDeactivated() {
        User admin = superAdmin(1L, StatutCompte.ACTIF);
        when(comptes.requireUser(Role.SUPER_ADMIN, 1L)).thenReturn(admin);
        when(users.countByRoleAndStatutCompte(Role.SUPER_ADMIN, StatutCompte.ACTIF)).thenReturn(1L);

        assertThatThrownBy(() -> service.delete(1L))
                .isInstanceOf(BusinessRuleException.class)
                .satisfies(e -> assertThat(((BusinessRuleException) e).getCode()).isEqualTo("DERNIER_SUPER_ADMIN"));
        verify(comptes, never()).deactivate(admin);
    }

    @Test
    void superAdminCanBeDeactivatedWhileAnotherIsActive() {
        User admin = superAdmin(2L, StatutCompte.ACTIF);
        when(comptes.requireUser(Role.SUPER_ADMIN, 2L)).thenReturn(admin);
        when(users.countByRoleAndStatutCompte(Role.SUPER_ADMIN, StatutCompte.ACTIF)).thenReturn(2L);

        service.delete(2L);

        verify(comptes).deactivate(admin);
    }

    @Test
    void deactivatingAnAlreadyInactiveSuperAdminIsAllowed() {
        User admin = superAdmin(3L, StatutCompte.INACTIF);
        when(comptes.requireUser(Role.SUPER_ADMIN, 3L)).thenReturn(admin);
        when(users.countByRoleAndStatutCompte(Role.SUPER_ADMIN, StatutCompte.ACTIF)).thenReturn(1L);

        service.delete(3L);

        verify(comptes).deactivate(admin);
    }

    @Test
    void onlySuperAdminAccountsAreLookedUp() {
        when(comptes.requireUser(Role.SUPER_ADMIN, 9L)).thenThrow(CompteErrors.compteIntrouvable(9L));

        assertThatThrownBy(() -> service.getById(9L)).hasMessageContaining("9");
        verify(users, never()).findById(9L);
    }

    private static User superAdmin(Long id, StatutCompte statut) {
        User user = new User();
        user.setId(id);
        user.addRole(Role.SUPER_ADMIN);
        user.setStatutCompte(statut);
        return user;
    }
}
