package com.g1.msidentiteins.service.compte;

import com.g1.msidentiteins.entity.Role;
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
 * Accounts of the roles whose profile lives elsewhere or that have no extra data: CHERCHEUR and
 * COMITE_RECHERCHE (profile in ms-recherche), AGENT_AMO, ADMIN_PHARMACIE and ANALYSTE_FRAUDE.
 * Same CRUD as the role services, on {@code users} only. The role is a parameter fixed by each
 * controller, never taken from the request; roles with their own table or rules
 * ({@link AccountRoles#WITH_ROLE_TABLE}, RECEPTIONNISTE, PATIENT) are rejected.
 */
@Service
@Transactional
public class CompteSimpleService {

    private final CompteSupport comptes;
    private final UserRepository users;
    private final CompteMapper compteMapper;

    public CompteSimpleService(CompteSupport comptes, UserRepository users, CompteMapper compteMapper) {
        this.comptes = comptes;
        this.users = users;
        this.compteMapper = compteMapper;
    }

    public CompteResponse create(Role role, CompteCreateRequest request) {
        requireSupported(role);
        return compteMapper.toResponse(comptes.createOrAddRole(role, request));
    }

    @Transactional(readOnly = true)
    public CompteResponse getById(Role role, Long id) {
        requireSupported(role);
        return compteMapper.toResponse(comptes.requireUser(role, id));
    }

    @Transactional(readOnly = true)
    public Page<CompteResponse> getAll(Role role, Pageable pageable) {
        requireSupported(role);
        return users.findAllByRole(role, pageable).map(compteMapper::toResponse);
    }

    public CompteResponse update(Role role, Long id, CompteUpdateRequest request) {
        requireSupported(role);
        User user = comptes.requireUser(role, id);
        comptes.applyCompteUpdate(user, request);
        return compteMapper.toResponse(user);
    }

    /** Takes the role away; the whole account is deactivated if it was its last role. */
    public void delete(Role role, Long id) {
        requireSupported(role);
        comptes.removeRole(comptes.requireUser(role, id), role);
    }

    private static void requireSupported(Role role) {
        if (role == null || !AccountRoles.SIMPLE.contains(role)) {
            throw CompteErrors.roleNonSupporte(role);
        }
    }
}
