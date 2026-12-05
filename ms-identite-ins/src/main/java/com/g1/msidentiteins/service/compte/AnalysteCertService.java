package com.g1.msidentiteins.service.compte;

import com.g1.msidentiteins.entity.AnalysteCert;
import com.g1.msidentiteins.entity.Role;
import com.g1.msidentiteins.entity.StatutAffectation;
import com.g1.msidentiteins.entity.User;
import com.g1.msidentiteins.mapper.AnalysteCertMapper;
import com.g1.msidentiteins.repository.AnalysteCertRepository;
import com.g1.msidentiteins.web.dto.compte.AnalysteCertCreateRequest;
import com.g1.msidentiteins.web.dto.compte.AnalysteCertResponse;
import com.g1.msidentiteins.web.dto.compte.AnalysteCertUpdateRequest;
import com.g1.msidentiteins.web.dto.compte.ChangementEquipeRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** {@link Role#ANALYSTE_CERT} accounts (G1, S3). */
@Service
@Transactional
public class AnalysteCertService extends AbstractUserRoleService<AnalysteCertCreateRequest, AnalysteCertUpdateRequest, AnalysteCertResponse> {

    private final AnalysteCertRepository analystes;
    private final AnalysteCertMapper mapper;

    public AnalysteCertService(CompteSupport comptes, AnalysteCertRepository analystes, AnalysteCertMapper mapper) {
        super(comptes);
        this.analystes = analystes;
        this.mapper = mapper;
    }

    @Override
    protected Role role() {
        return Role.ANALYSTE_CERT;
    }

    @Override
    public AnalysteCertResponse create(AnalysteCertCreateRequest request) {
        String matricule = request.matriculeCert().trim();
        if (analystes.existsByMatriculeCert(matricule)) {
            throw CompteErrors.identifiantDejaUtilise("matricule_cert");
        }
        User user = createUser(request.compte());
        AnalysteCert analyste = mapper.toEntity(request);
        analyste.setUser(user);
        analyste.setMatriculeCert(matricule);
        if (analyste.getStatutAffectation() == null) {
            analyste.setStatutAffectation(StatutAffectation.ACTIVE);
        }
        return mapper.toResponse(analystes.save(analyste));
    }

    @Override
    @Transactional(readOnly = true)
    public AnalysteCertResponse getById(Long id) {
        return mapper.toResponse(requireAnalyste(id));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<AnalysteCertResponse> getAll(Pageable pageable) {
        return analystes.findAllBy(pageable).map(mapper::toResponse);
    }

    @Override
    public AnalysteCertResponse update(Long id, AnalysteCertUpdateRequest request) {
        AnalysteCert analyste = requireAnalyste(id);
        if (request.matriculeCert() != null
                && analystes.existsByMatriculeCertAndUserIdNot(request.matriculeCert().trim(), id)) {
            throw CompteErrors.identifiantDejaUtilise("matricule_cert");
        }
        mapper.update(request, analyste);
        if (request.matriculeCert() != null) {
            analyste.setMatriculeCert(request.matriculeCert().trim());
        }
        applyCompteUpdate(analyste.getUser(), request.compte());
        return mapper.toResponse(analyste);
    }

    /** Moves the analyst to another CERT team. */
    public AnalysteCertResponse changerEquipe(Long id, ChangementEquipeRequest request) {
        AnalysteCert analyste = requireAnalyste(id);
        analyste.setEquipeAffectation(request.equipeAffectation());
        comptes.touch(analyste.getUser());
        return mapper.toResponse(analyste);
    }

    private AnalysteCert requireAnalyste(Long id) {
        requireUser(id);
        return analystes.findWithUserByUserId(id).orElseThrow(() -> CompteErrors.compteIntrouvable(id));
    }

    @Override
    protected void deleteRoleData(Long userId) {
        analystes.deleteById(userId);
    }
}
