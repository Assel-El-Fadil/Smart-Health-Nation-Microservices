package com.g1.msidentiteins.service.compte;

import com.g1.msidentiteins.entity.AffectationEtablissement;
import com.g1.msidentiteins.entity.DeclarantHopital;
import com.g1.msidentiteins.entity.Role;
import com.g1.msidentiteins.entity.User;
import com.g1.msidentiteins.mapper.DeclarantHopitalMapper;
import com.g1.msidentiteins.repository.DeclarantHopitalRepository;
import com.g1.msidentiteins.web.dto.compte.DeclarantHopitalCreateRequest;
import com.g1.msidentiteins.web.dto.compte.DeclarantHopitalResponse;
import com.g1.msidentiteins.web.dto.compte.DeclarantHopitalUpdateRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

/**
 * {@link Role#DECLARANT_HOPITAL} accounts (G1, S3), with any number of établissement affectations
 * whose service is DSI, RSSI or SOC_LOCAL.
 */
@Service
@Transactional
public class DeclarantHopitalService extends AbstractUserRoleService<DeclarantHopitalCreateRequest, DeclarantHopitalUpdateRequest, DeclarantHopitalResponse> {

    private final DeclarantHopitalRepository declarants;
    private final DeclarantHopitalMapper mapper;
    private final AffectationEtablissementService affectations;

    public DeclarantHopitalService(CompteSupport comptes, DeclarantHopitalRepository declarants,
                                   DeclarantHopitalMapper mapper, AffectationEtablissementService affectations) {
        super(comptes);
        this.declarants = declarants;
        this.mapper = mapper;
        this.affectations = affectations;
    }

    @Override
    protected Role role() {
        return Role.DECLARANT_HOPITAL;
    }

    @Override
    public DeclarantHopitalResponse create(DeclarantHopitalCreateRequest request) {
        String matricule = request.matriculeProfessionnel().trim();
        if (declarants.existsByMatriculeProfessionnel(matricule)) {
            throw CompteErrors.identifiantDejaUtilise("matricule_professionnel");
        }
        User user = createUser(request.compte());
        DeclarantHopital declarant = mapper.toEntity(request);
        declarant.setUser(user);
        declarant.setMatriculeProfessionnel(matricule);
        declarant = declarants.save(declarant);
        List<AffectationEtablissement> created = affectations.addAll(user, role(), request.affectations());
        return mapper.toResponse(declarant, created);
    }

    @Override
    @Transactional(readOnly = true)
    public DeclarantHopitalResponse getById(Long id) {
        return mapper.toResponse(requireDeclarant(id), affectations.ofUser(role(), id));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<DeclarantHopitalResponse> getAll(Pageable pageable) {
        Page<DeclarantHopital> page = declarants.findAllBy(pageable);
        Map<Long, List<AffectationEtablissement>> byUser =
                affectations.byUser(role(), page.map(DeclarantHopital::getUserId).getContent());
        return page.map(d -> mapper.toResponse(d, byUser.getOrDefault(d.getUserId(), List.of())));
    }

    @Override
    public DeclarantHopitalResponse update(Long id, DeclarantHopitalUpdateRequest request) {
        DeclarantHopital declarant = requireDeclarant(id);
        if (request.matriculeProfessionnel() != null
                && declarants.existsByMatriculeProfessionnelAndUserIdNot(request.matriculeProfessionnel().trim(), id)) {
            throw CompteErrors.identifiantDejaUtilise("matricule_professionnel");
        }
        mapper.update(request, declarant);
        if (request.matriculeProfessionnel() != null) {
            declarant.setMatriculeProfessionnel(request.matriculeProfessionnel().trim());
        }
        applyCompteUpdate(declarant.getUser(), request.compte());
        return mapper.toResponse(declarant, affectations.ofUser(role(), id));
    }

    private DeclarantHopital requireDeclarant(Long id) {
        requireUser(id);
        return declarants.findWithUserByUserId(id).orElseThrow(() -> CompteErrors.compteIntrouvable(id));
    }

    @Override
    protected void deleteRoleData(Long userId) {
        declarants.deleteById(userId);
        affectations.deleteAll(role(), userId);
    }
}
