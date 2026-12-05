package com.g1.msidentiteins.service.compte;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/**
 * Common CRUD contract of the account services (one per role).
 *
 * @param <ID> identifier type
 * @param <C>  create request
 * @param <U>  (partial) update request
 * @param <R>  response
 */
public interface CrudService<ID, C, U, R> {

    R create(C request);

    R getById(ID id);

    Page<R> getAll(Pageable pageable);

    R update(ID id, U request);

    /** Soft delete: the account is deactivated, never removed. */
    void delete(ID id);
}
