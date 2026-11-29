package com.g1.msidentiteins.service.compte;

import com.g1.msidentiteins.entity.Role;
import com.g1.msidentiteins.entity.StatutCompte;
import com.g1.msidentiteins.entity.User;
import com.g1.msidentiteins.mapper.CompteMapper;
import com.g1.msidentiteins.repository.UserRepository;
import com.g1.msidentiteins.web.dto.compte.CompteCreateRequest;
import com.g1.msidentiteins.web.dto.compte.CompteUpdateRequest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.Locale;

/**
 * Account ({@code users}) logic shared by every account service. Always called inside the calling
 * service's transaction, with the role that service manages (never a role from a request).
 */
@Component
public class CompteSupport {

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final CompteMapper compteMapper;
    private final CurrentActor currentActor;

    public CompteSupport(UserRepository users, PasswordEncoder passwordEncoder, CompteMapper compteMapper,
                         CurrentActor currentActor) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.compteMapper = compteMapper;
        this.currentActor = currentActor;
    }

    /**
     * Creates and saves the {@code users} row: unique lower-case email, password hashed with the
     * application's PasswordEncoder, the given role, ACTIF status, audit fields.
     */
    public User createUser(Role role, CompteCreateRequest request) {
        String email = normaliseEmail(request.email());
        if (users.existsByEmailIgnoreCase(email)) {
            throw CompteErrors.emailDejaUtilise();
        }
        User user = compteMapper.toUser(request);
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setRole(role);
        user.setStatutCompte(StatutCompte.ACTIF);
        String actor = currentActor.id();
        user.setCreatedBy(actor);
        user.setUpdatedBy(actor);
        return users.save(user);
    }

    /** The account with this id if it exists AND has this role; otherwise 404 (same answer for both). */
    public User requireUser(Role role, Long id) {
        return users.findById(id)
                .filter(user -> user.getRole() == role)
                .orElseThrow(() -> CompteErrors.compteIntrouvable(id));
    }

    /** Partial update of the common fields (null = unchanged); a new email must be unused, a new password is hashed. */
    public void applyCompteUpdate(User user, CompteUpdateRequest request) {
        if (request != null) {
            if (request.email() != null) {
                String email = normaliseEmail(request.email());
                if (!email.equals(user.getEmail()) && users.existsByEmailIgnoreCase(email)) {
                    throw CompteErrors.emailDejaUtilise();
                }
                user.setEmail(email);
            }
            compteMapper.updateUser(request, user);
            if (request.password() != null) {
                user.setPasswordHash(passwordEncoder.encode(request.password()));
            }
        }
        touch(user);
    }

    /** Soft delete. */
    public void deactivate(User user) {
        user.setStatutCompte(StatutCompte.INACTIF);
        touch(user);
    }

    public void touch(User user) {
        user.setUpdatedBy(currentActor.id());
    }

    static String normaliseEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
