package com.g1.msidentiteins.service.compte;

import com.g1.msidentiteins.entity.Role;
import com.g1.msidentiteins.entity.User;
import com.g1.msidentiteins.web.dto.compte.CompteCreateRequest;
import com.g1.msidentiteins.web.dto.compte.CompteUpdateRequest;
import org.springframework.transaction.annotation.Transactional;

/**
 * Base of the role services. Each subclass handles exactly one {@link Role}: the role is fixed by
 * the service, never taken from a request, and changing an account's role is not supported.
 * Shared account logic lives in {@link CompteSupport}.
 */
public abstract class AbstractUserRoleService<C, U, R> implements CrudService<Long, C, U, R> {

    protected final CompteSupport comptes;

    protected AbstractUserRoleService(CompteSupport comptes) {
        this.comptes = comptes;
    }

    /** The single role this service manages. */
    protected abstract Role role();

    /** Soft delete: the account is deactivated (statut_compte = INACTIF), never removed. */
    @Override
    @Transactional
    public void delete(Long id) {
        comptes.deactivate(requireUser(id));
    }

    /** Creates the {@code users} row with this service's role (in the caller's transaction). */
    protected User createUser(CompteCreateRequest request) {
        return comptes.createUser(role(), request);
    }

    /** The account with this id if it exists AND has this service's role; otherwise 404. */
    protected User requireUser(Long id) {
        return comptes.requireUser(role(), id);
    }

    protected void applyCompteUpdate(User user, CompteUpdateRequest request) {
        comptes.applyCompteUpdate(user, request);
    }
}
