package com.g1.msidentiteins.service.compte;

import com.g1.msidentiteins.entity.Role;
import com.g1.msidentiteins.entity.StatutCompte;
import com.g1.msidentiteins.entity.User;
import com.g1.msidentiteins.mapper.CompteMapper;
import com.g1.msidentiteins.repository.UserRepository;
import com.g1.msidentiteins.web.dto.compte.CompteCreateRequest;
import com.g1.msidentiteins.web.dto.compte.CompteResponse;
import com.g1.msidentiteins.web.dto.compte.CompteUpdateRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * {@link Role#SUPER_ADMIN} accounts: plain {@code users} rows, same CRUD as the other plain accounts,
 * plus one rule: the last ACTIVE super admin cannot be deactivated (the platform would be left
 * without an administrator; recovery would need a restart with {@code SUPER_ADMIN_*} set).
 * Only SUPER_ADMIN users reach this service (see {@code SuperAdminController}).
 */
@Service
@Transactional
public class SuperAdminService {

    private static final Role ROLE = Role.SUPER_ADMIN;

    private final CompteSupport comptes;
    private final UserRepository users;
    private final CompteMapper compteMapper;

    public SuperAdminService(CompteSupport comptes, UserRepository users, CompteMapper compteMapper) {
        this.comptes = comptes;
        this.users = users;
        this.compteMapper = compteMapper;
    }

    public CompteResponse create(CompteCreateRequest request) {
        return compteMapper.toResponse(comptes.createUser(ROLE, request));
    }

    @Transactional(readOnly = true)
    public CompteResponse getById(Long id) {
        return compteMapper.toResponse(comptes.requireUser(ROLE, id));
    }

    @Transactional(readOnly = true)
    public Page<CompteResponse> getAll(Pageable pageable) {
        return users.findAllByRole(ROLE, pageable).map(compteMapper::toResponse);
    }

    public CompteResponse update(Long id, CompteUpdateRequest request) {
        User user = comptes.requireUser(ROLE, id);
        comptes.applyCompteUpdate(user, request);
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
