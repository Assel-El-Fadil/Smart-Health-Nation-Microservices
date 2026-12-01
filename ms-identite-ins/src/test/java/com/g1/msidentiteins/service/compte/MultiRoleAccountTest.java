package com.g1.msidentiteins.service.compte;

import com.g1.msidentiteins.entity.Role;
import com.g1.msidentiteins.entity.StatutCompte;
import com.g1.msidentiteins.entity.User;
import com.g1.msidentiteins.web.dto.compte.CompteCreateRequest;
import com.g1.msidentiteins.web.dto.compte.CompteResponse;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** One person = one account (by CIN) with several roles; SUPER_ADMIN accounts stay separate. */
class MultiRoleAccountTest {

    private final ServiceTestSupport t = new ServiceTestSupport();
    private final CompteSimpleService simple = new CompteSimpleService(t.comptes, t.users, t.compteMapper);

    @Test
    void newCinCreatesAnAccountWithoutPassword() {
        CompteResponse created = simple.create(Role.PHARMACIEN, request(" ab123456 ", "Sara@Example.ma"));

        assertThat(created.cin()).isEqualTo("AB123456");
        assertThat(created.email()).isEqualTo("sara@example.ma");
        assertThat(created.roles()).containsExactly(Role.PHARMACIEN);
    }

    @Test
    void existingCinGetsTheRoleAddedInsteadOfASecondAccount() {
        User existing = person(Role.MEDECIN);
        when(t.users.findByCin("AB123456")).thenReturn(Optional.of(existing));

        CompteResponse response = simple.create(Role.PHARMACIEN, request("AB123456", "SARA@example.ma"));

        assertThat(response.id()).isEqualTo(7L);
        assertThat(response.roles()).containsExactly(Role.MEDECIN, Role.PHARMACIEN);
        assertThat(existing.getNom()).as("existing fields kept").isEqualTo("Haddad");
        verify(t.users, never()).save(any());
    }

    @Test
    void addingARoleNeedsTheSameEmail() {
        when(t.users.findByCin("AB123456")).thenReturn(Optional.of(person(Role.MEDECIN)));

        ServiceTestSupport.assertApiError(() -> simple.create(Role.PHARMACIEN, request("AB123456", "other@example.ma")),
                HttpStatus.CONFLICT, "EMAIL_DIFFERENT_POUR_CE_CIN");
    }

    @Test
    void sameRoleTwiceIsAConflict() {
        when(t.users.findByCin("AB123456")).thenReturn(Optional.of(person(Role.PHARMACIEN)));

        ServiceTestSupport.assertApiError(() -> simple.create(Role.PHARMACIEN, request("AB123456", "sara@example.ma")),
                HttpStatus.CONFLICT, "ROLE_DEJA_ATTRIBUE");
    }

    @Test
    void noRoleCanBeAddedToADeactivatedAccount() {
        User inactive = person(Role.MEDECIN);
        inactive.setStatutCompte(StatutCompte.INACTIF);
        when(t.users.findByCin("AB123456")).thenReturn(Optional.of(inactive));

        ServiceTestSupport.assertApiError(() -> simple.create(Role.PHARMACIEN, request("AB123456", "sara@example.ma")),
                HttpStatus.UNPROCESSABLE_ENTITY, "COMPTE_INACTIF");
        assertThat(inactive.getRoles()).containsExactly(Role.MEDECIN);
    }

    @Test
    void superAdminAccountsNeverGetAnotherRole() {
        when(t.users.findByCin("AB123456")).thenReturn(Optional.of(person(Role.SUPER_ADMIN)));

        ServiceTestSupport.assertApiError(() -> simple.create(Role.PHARMACIEN, request("AB123456", "sara@example.ma")),
                HttpStatus.UNPROCESSABLE_ENTITY, "COMPTE_ADMINISTRATEUR_EXCLUSIF");
    }

    @Test
    void emailOfAnotherPersonIsAConflict() {
        when(t.users.existsByEmailIgnoreCase("sara@example.ma")).thenReturn(true);

        ServiceTestSupport.assertApiError(() -> simple.create(Role.PHARMACIEN, request("AB123456", "sara@example.ma")),
                HttpStatus.CONFLICT, "EMAIL_DEJA_UTILISE");
    }

    @Test
    void removingOneOfSeveralRolesKeepsTheAccountActive() {
        User user = person(Role.MEDECIN);
        user.addRole(Role.PHARMACIEN);
        when(t.users.findById(7L)).thenReturn(Optional.of(user));

        simple.delete(Role.PHARMACIEN, 7L);

        assertThat(user.getRoles()).containsExactly(Role.MEDECIN);
        assertThat(user.getStatutCompte()).isEqualTo(StatutCompte.ACTIF);
    }

    @Test
    void removingTheLastRoleDeactivatesTheAccountAndKeepsTheRole() {
        User user = person(Role.PHARMACIEN);
        when(t.users.findById(7L)).thenReturn(Optional.of(user));

        simple.delete(Role.PHARMACIEN, 7L);

        assertThat(user.getRoles()).containsExactly(Role.PHARMACIEN);
        assertThat(user.getStatutCompte()).isEqualTo(StatutCompte.INACTIF);
    }

    @Test
    void changingTheCinToOneInUseIsAConflict() {
        User user = person(Role.PHARMACIEN);
        when(t.users.existsByCin("CD999999")).thenReturn(true);

        ServiceTestSupport.assertApiError(() -> t.comptes.applyCompteUpdate(user,
                        new com.g1.msidentiteins.web.dto.compte.CompteUpdateRequest(null, null, "cd999999", null, null)),
                HttpStatus.CONFLICT, "CIN_DEJA_UTILISE");
        assertThat(user.getCin()).isEqualTo("AB123456");
    }

    private static CompteCreateRequest request(String cin, String email) {
        return new CompteCreateRequest("Haddad", "Sara", cin, email, null);
    }

    private static User person(Role role) {
        User user = new User();
        user.setId(7L);
        user.setNom("Haddad");
        user.setPrenom("Sara");
        user.setCin("AB123456");
        user.setEmail("sara@example.ma");
        user.addRole(role);
        user.setStatutCompte(StatutCompte.ACTIF);
        return user;
    }
}
