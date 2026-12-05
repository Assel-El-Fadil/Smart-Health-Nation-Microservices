package com.g1.msidentiteins.service.compte;

import com.g1.msidentiteins.entity.Role;
import com.g1.msidentiteins.entity.User;
import com.g1.msidentiteins.web.dto.compte.CompteCreateRequest;
import com.g1.msidentiteins.web.dto.compte.CompteUpdateRequest;
import org.springframework.transaction.annotation.Transactional;

/**
 * Base of the role services. Each subclass handles exactly one {@link Role}: the role is fixed by
 * the service, never taken from a request. An account may hold several roles; each role service
 * only sees and changes its own role's data.
 * Shared account logic lives in {@link CompteSupport}.
 */
public abstract class AbstractUserRoleService<C, U, R> implements CrudService<Long, C, U, R> {

    protected final CompteSupport comptes;

    protected AbstractUserRoleService(CompteSupport comptes) {
        this.comptes = comptes;
    }

    /** The single role this service manages. */
    protected abstract Role role();

    /**
     * Takes this role away from the account. If the account has other roles, this role's data is
     * deleted ({@link #deleteRoleData}) and the others are untouched; if it was the last role, the
     * whole account is deactivated (soft delete, data kept).
     */
    @Override
    @Transactional
    public void delete(Long id) {
        User user = requireUser(id);
        if (!comptes.removeRole(user, role())) {
            deleteRoleData(id);
        }
    }

    /** Deletes this role's own data (role table row, affectations) after the role was removed. */
    protected void deleteRoleData(Long userId) {
    }

    /** The account of the request's CIN with this role added, or a new account (in the caller's transaction). */
    protected User createUser(CompteCreateRequest request) {
        return comptes.createOrAddRole(role(), request);
    }

    /** The account with this id if it exists AND has this service's role; otherwise 404. */
    protected User requireUser(Long id) {
        return comptes.requireUser(role(), id);
    }

    protected void applyCompteUpdate(User user, CompteUpdateRequest request) {
        comptes.applyCompteUpdate(user, request);
    }
}
