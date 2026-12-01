package com.g1.msidentiteins.service.compte;

import com.g1.msidentiteins.entity.Role;
import com.g1.msidentiteins.entity.StatutCompte;
import com.g1.msidentiteins.entity.User;
import com.g1.msidentiteins.mapper.CompteMapper;
import com.g1.msidentiteins.repository.UserRepository;
import com.g1.msidentiteins.web.dto.compte.CompteResponse;
import com.g1.msidentiteins.web.dto.compte.SuperAdminCreateRequest;
import com.g1.msidentiteins.web.dto.compte.SuperAdminUpdateRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * {@link Role#SUPER_ADMIN} accounts: administrator-only accounts (no other role) that log in with
 * e-mail + password, never with CIN + OTP. Rules: unique e-mail and CIN (CIN optional here), and
 * the last ACTIVE super admin cannot be deactivated (recovery would need a restart with
 * {@code SUPER_ADMIN_*} set). Only SUPER_ADMIN users reach this service (see {@code SuperAdminController}).
 */
@Service
@Transactional
public class SuperAdminService {

    private static final Role ROLE = Role.SUPER_ADMIN;

    private final CompteSupport comptes;
    private final UserRepository users;
    private final CompteMapper compteMapper;
    private final PasswordEncoder passwordEncoder;
    private final CurrentActor currentActor;

    public SuperAdminService(CompteSupport comptes, UserRepository users, CompteMapper compteMapper,
                             PasswordEncoder passwordEncoder, CurrentActor currentActor) {
        this.comptes = comptes;
        this.users = users;
        this.compteMapper = compteMapper;
        this.passwordEncoder = passwordEncoder;
        this.currentActor = currentActor;
    }

    public CompteResponse create(SuperAdminCreateRequest request) {
        return compteMapper.toResponse(createAccount(request));
    }

    /** Creates and saves a SUPER_ADMIN account (also used by the startup bootstrap). */
    public User createAccount(SuperAdminCreateRequest request) {
        String email = CompteSupport.normaliseEmail(request.email());
        if (users.existsByEmailIgnoreCase(email)) {
            throw CompteErrors.emailDejaUtilise();
        }
        String cin = request.cin() == null || request.cin().isBlank() ? null : CompteSupport.normaliseCin(request.cin());
        if (cin != null && users.existsByCin(cin)) {
            throw CompteErrors.cinDejaUtilise();
        }
        User user = new User();
        user.setNom(request.nom().trim());
        user.setPrenom(request.prenom().trim());
        user.setEmail(email);
        user.setCin(cin);
        user.setTelephone(request.telephone());
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.addRole(ROLE);
        user.setStatutCompte(StatutCompte.ACTIF);
        String actor = currentActor.id();
        user.setCreatedBy(actor);
        user.setUpdatedBy(actor);
        return users.save(user);
    }

    @Transactional(readOnly = true)
    public CompteResponse getById(Long id) {
        return compteMapper.toResponse(comptes.requireUser(ROLE, id));
    }

    @Transactional(readOnly = true)
    public Page<CompteResponse> getAll(Pageable pageable) {
        return users.findAllByRole(ROLE, pageable).map(compteMapper::toResponse);
    }

    public CompteResponse update(Long id, SuperAdminUpdateRequest request) {
        User user = comptes.requireUser(ROLE, id);
        comptes.applyCompteUpdate(user, request.compte());
        if (request.password() != null) {
            user.setPasswordHash(passwordEncoder.encode(request.password()));
        }
        return compteMapper.toResponse(user);
    }

    /** Soft delete (statut_compte = INACTIF); refused (422 DERNIER_SUPER_ADMIN) for the last active one. */
    public void delete(Long id) {
        User user = comptes.requireUser(ROLE, id);
        if (user.getStatutCompte() == StatutCompte.ACTIF
                && users.countByRoleAndStatutCompte(ROLE, StatutCompte.ACTIF) <= 1) {
            throw CompteErrors.dernierSuperAdmin();
        }
        comptes.deactivate(user);
    }
}
