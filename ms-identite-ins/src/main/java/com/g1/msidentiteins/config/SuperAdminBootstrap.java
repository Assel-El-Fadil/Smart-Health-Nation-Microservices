package com.g1.msidentiteins.config;

import com.g1.msidentiteins.entity.Role;
import com.g1.msidentiteins.entity.StatutCompte;
import com.g1.msidentiteins.entity.User;
import com.g1.msidentiteins.repository.UserRepository;
import com.g1.msidentiteins.service.compte.CompteSupport;
import com.g1.msidentiteins.service.compte.SuperAdminService;
import com.g1.msidentiteins.web.dto.compte.SuperAdminCreateRequest;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Makes sure the platform has an administrator, in every profile, without a password in code or
 * migrations. At startup, when {@code SUPER_ADMIN_EMAIL} and {@code SUPER_ADMIN_PASSWORD} are set
 * and NO active {@link Role#SUPER_ADMIN} exists:
 * <ul>
 *     <li>no account with that email: a SUPER_ADMIN account is created;</li>
 *     <li>an INACTIVE super admin with that email: it is reactivated with the configured password
 *     (recovery path when every administrator was deactivated or locked out);</li>
 *     <li>an account of ANOTHER role with that email: startup fails; an existing user is never
 *     silently promoted to administrator.</li>
 * </ul>
 * When an active super admin already exists nothing is touched (a changed password in the env does
 * not overwrite the stored one). Only one of the two variables set is a configuration error.
 * Concurrent instances: the unique email constraint lets only one of them create the account.
 */
@Component
class SuperAdminBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(SuperAdminBootstrap.class);
    private static final Role ROLE = Role.SUPER_ADMIN;

    private final SuperAdminProperties properties;
    private final UserRepository users;
    private final SuperAdminService superAdmins;
    private final CompteSupport comptes;
    private final PasswordEncoder passwordEncoder;
    private final Validator validator;
    private final TransactionTemplate transaction;

    SuperAdminBootstrap(SuperAdminProperties properties, UserRepository users, SuperAdminService superAdmins,
                        CompteSupport comptes, PasswordEncoder passwordEncoder, Validator validator,
                        TransactionTemplate transaction) {
        this.properties = properties;
        this.users = users;
        this.superAdmins = superAdmins;
        this.comptes = comptes;
        this.passwordEncoder = passwordEncoder;
        this.validator = validator;
        this.transaction = transaction;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!properties.configured()) {
            if (users.countByRoleAndStatutCompte(ROLE, StatutCompte.ACTIF) == 0) {
                log.warn("No active SUPER_ADMIN account and SUPER_ADMIN_EMAIL / SUPER_ADMIN_PASSWORD are not set: "
                        + "only the comptes.gestion client scope can manage accounts.");
            }
            return;
        }
        if (!properties.complete()) {
            throw new IllegalStateException("Set both SUPER_ADMIN_EMAIL and SUPER_ADMIN_PASSWORD, or neither.");
        }
        SuperAdminCreateRequest request = new SuperAdminCreateRequest(
                properties.nom(), properties.prenom(), properties.email().trim(), properties.password(), null, null);
        Set<ConstraintViolation<SuperAdminCreateRequest>> violations = validator.validate(request);
        if (!violations.isEmpty()) {
            // field names and messages only, never the submitted values
            throw new IllegalStateException("Invalid SUPER_ADMIN_* configuration: " + violations.stream()
                    .map(v -> v.getPropertyPath() + " " + v.getMessage()).sorted().collect(Collectors.joining(", ")));
        }
        try {
            transaction.executeWithoutResult(status -> ensureSuperAdmin(request));
        } catch (DataIntegrityViolationException e) {
            log.info("SUPER_ADMIN account {} was created concurrently by another instance.", request.email());
        }
    }

    private void ensureSuperAdmin(SuperAdminCreateRequest request) {
        if (users.countByRoleAndStatutCompte(ROLE, StatutCompte.ACTIF) > 0) {
            log.info("An active SUPER_ADMIN account exists; super admin bootstrap skipped.");
            return;
        }
        Optional<User> existing = users.findByEmailIgnoreCase(request.email());
        if (existing.isEmpty()) {
            User created = superAdmins.createAccount(request);
            log.info("Created SUPER_ADMIN account {} (id {}).", created.getEmail(), created.getId());
            return;
        }
        User user = existing.get();
        if (!user.hasRole(ROLE)) {
            throw new IllegalStateException("SUPER_ADMIN_EMAIL " + user.getEmail() + " belongs to an existing "
                    + user.rolesInOrder() + " account; refusing to promote it. Use another email.");
        }
        user.setStatutCompte(StatutCompte.ACTIF);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        comptes.touch(user);
        log.warn("Reactivated SUPER_ADMIN account {} with the configured password (no active super admin was left).",
                user.getEmail());
    }
}
