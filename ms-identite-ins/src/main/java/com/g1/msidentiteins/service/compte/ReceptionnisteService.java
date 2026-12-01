package com.g1.msidentiteins.service.compte;

import com.g1.msidentiteins.entity.AffectationEtablissement;
import com.g1.msidentiteins.entity.Role;
import com.g1.msidentiteins.entity.StatutAffectation;
import com.g1.msidentiteins.entity.User;
import com.g1.msidentiteins.mapper.ReceptionnisteMapper;
import com.g1.msidentiteins.repository.UserRepository;
import com.g1.msidentiteins.web.dto.compte.AffectationRequest;
import com.g1.msidentiteins.web.dto.compte.ReceptionnisteCreateRequest;
import com.g1.msidentiteins.web.dto.compte.ReceptionnisteResponse;
import com.g1.msidentiteins.web.dto.compte.ReceptionnisteUpdateRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

/**
 * {@link Role#RECEPTIONNISTE} accounts (G5). No role table: a plain account plus at most one
 * ACTIVE établissement affectation, created together with the account.
 */
@Service
@Transactional
public class ReceptionnisteService extends AbstractUserRoleService<ReceptionnisteCreateRequest, ReceptionnisteUpdateRequest, ReceptionnisteResponse> {

    private final UserRepository users;
    private final ReceptionnisteMapper mapper;
    private final AffectationEtablissementService affectations;

    public ReceptionnisteService(CompteSupport comptes, UserRepository users, ReceptionnisteMapper mapper,
                                 AffectationEtablissementService affectations) {
        super(comptes);
        this.users = users;
        this.mapper = mapper;
        this.affectations = affectations;
    }

    @Override
    protected Role role() {
        return Role.RECEPTIONNISTE;
    }

    @Override
    public ReceptionnisteResponse create(ReceptionnisteCreateRequest request) {
        User user = createUser(request.compte());
        List<AffectationEtablissement> created = affectations.addAll(user, role(), List.of(new AffectationRequest(
                request.etablissementId(), request.serviceAffectation(), StatutAffectation.ACTIVE)));
        return mapper.toResponse(user, created);
    }

    @Override
    @Transactional(readOnly = true)
    public ReceptionnisteResponse getById(Long id) {
        return mapper.toResponse(requireUser(id), affectations.ofUser(role(), id));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ReceptionnisteResponse> getAll(Pageable pageable) {
        Page<User> page = users.findAllByRole(Role.RECEPTIONNISTE, pageable);
        Map<Long, List<AffectationEtablissement>> byUser = affectations.byUser(role(), page.map(User::getId).getContent());
        return page.map(u -> mapper.toResponse(u, byUser.getOrDefault(u.getId(), List.of())));
    }

    @Override
    public ReceptionnisteResponse update(Long id, ReceptionnisteUpdateRequest request) {
        User user = requireUser(id);
        applyCompteUpdate(user, request.compte());
        return mapper.toResponse(user, affectations.ofUser(role(), id));
    }

    @Override
    protected void deleteRoleData(Long userId) {
        affectations.deleteAll(role(), userId);
    }
}
