package com.g1.msidentiteins.config;

import com.g1.msidentiteins.entity.Role;
import com.g1.msidentiteins.entity.StatutCompte;
import com.g1.msidentiteins.entity.User;
import com.g1.msidentiteins.repository.UserRepository;
import com.g1.msidentiteins.service.compte.CompteSupport;
import com.g1.msidentiteins.service.compte.SuperAdminService;
import com.g1.msidentiteins.web.dto.compte.SuperAdminCreateRequest;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.Optional;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SuperAdminBootstrapTest {

    private static final jakarta.validation.ValidatorFactory FACTORY = Validation.buildDefaultValidatorFactory();
    private static final String EMAIL = "admin@example.ma";
    private static final String PASSWORD = "motdepasse-solide";

    private final UserRepository users = mock(UserRepository.class);
    private final CompteSupport comptes = mock(CompteSupport.class);
    private final SuperAdminService superAdmins = mock(SuperAdminService.class);
    private final PasswordEncoder encoder = mock(PasswordEncoder.class);
    private final TransactionTemplate transaction = mock(TransactionTemplate.class);
    private final Validator validator = FACTORY.getValidator();

    @AfterAll
    static void close() {
        FACTORY.close();
    }

    @BeforeEach
    @SuppressWarnings("unchecked")
    void runTransactionInline() {
        doAnswer(invocation -> {
            ((Consumer<TransactionStatus>) invocation.getArgument(0)).accept(null);
            return null;
        }).when(transaction).executeWithoutResult(any());
        when(superAdmins.createAccount(any())).thenAnswer(i -> {
            User user = new User();
            user.setId(1L);
            user.setEmail(((SuperAdminCreateRequest) i.getArgument(0)).email());
            return user;
        });
    }

    private SuperAdminBootstrap bootstrap(String email, String password) {
        return new SuperAdminBootstrap(new SuperAdminProperties(email, password, "Administrateur", "Plateforme"),
                users, superAdmins, comptes, encoder, validator, transaction);
    }

    @Test
    void createsTheSuperAdminWhenNoneIsActive() {
        when(users.countByRoleAndStatutCompte(Role.SUPER_ADMIN, StatutCompte.ACTIF)).thenReturn(0L);
        when(users.findByEmailIgnoreCase(EMAIL)).thenReturn(Optional.empty());

        bootstrap(" " + EMAIL + " ", PASSWORD).run(null);

        ArgumentCaptor<SuperAdminCreateRequest> request = ArgumentCaptor.forClass(SuperAdminCreateRequest.class);
        verify(superAdmins).createAccount(request.capture());
        assertThat(request.getValue().email()).isEqualTo(EMAIL);
        assertThat(request.getValue().password()).isEqualTo(PASSWORD);
        assertThat(request.getValue().nom()).isEqualTo("Administrateur");
    }

    @Test
    void doesNothingWhenAnActiveSuperAdminExists() {
        when(users.countByRoleAndStatutCompte(Role.SUPER_ADMIN, StatutCompte.ACTIF)).thenReturn(1L);

        bootstrap(EMAIL, PASSWORD).run(null);

        verify(superAdmins, never()).createAccount(any());
        verify(encoder, never()).encode(anyString());
    }

    @Test
    void reactivatesAnInactiveSuperAdminWithTheConfiguredPassword() {
        User inactive = new User();
        inactive.setEmail(EMAIL);
        inactive.addRole(Role.SUPER_ADMIN);
        inactive.setStatutCompte(StatutCompte.INACTIF);
        when(users.countByRoleAndStatutCompte(Role.SUPER_ADMIN, StatutCompte.ACTIF)).thenReturn(0L);
        when(users.findByEmailIgnoreCase(EMAIL)).thenReturn(Optional.of(inactive));
        when(encoder.encode(PASSWORD)).thenReturn("{bcrypt}hash");

        bootstrap(EMAIL, PASSWORD).run(null);

        assertThat(inactive.getStatutCompte()).isEqualTo(StatutCompte.ACTIF);
        assertThat(inactive.getPasswordHash()).isEqualTo("{bcrypt}hash");
        verify(superAdmins, never()).createAccount(any());
    }

    @Test
    void neverPromotesAnAccountOfAnotherRole() {
        User medecin = new User();
        medecin.setEmail(EMAIL);
        medecin.addRole(Role.MEDECIN);
        medecin.setStatutCompte(StatutCompte.ACTIF);
        when(users.countByRoleAndStatutCompte(Role.SUPER_ADMIN, StatutCompte.ACTIF)).thenReturn(0L);
        when(users.findByEmailIgnoreCase(EMAIL)).thenReturn(Optional.of(medecin));

        assertThatThrownBy(() -> bootstrap(EMAIL, PASSWORD).run(null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("MEDECIN");
        assertThat(medecin.getRoles()).containsExactly(Role.MEDECIN);
    }

    @Test
    void halfConfiguredIsAStartupError() {
        assertThatThrownBy(() -> bootstrap(EMAIL, "").run(null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("both");
        assertThatThrownBy(() -> bootstrap(null, PASSWORD).run(null))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void invalidValuesFailWithoutEchoingThePassword() {
        assertThatThrownBy(() -> bootstrap("not-an-email", "short").run(null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("email")
                .hasMessageContaining("password")
                .hasMessageNotContaining("short");
    }

    @Test
    void notConfiguredSkipsQuietly() {
        bootstrap(null, null).run(null);
        bootstrap("", " ").run(null);

        verify(transaction, never()).executeWithoutResult(any());
        verify(superAdmins, never()).createAccount(any());
    }
}
