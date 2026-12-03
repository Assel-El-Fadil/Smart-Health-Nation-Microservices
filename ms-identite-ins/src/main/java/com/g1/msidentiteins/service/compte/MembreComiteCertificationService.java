package com.g1.msidentiteins.service.compte;

import com.g1.msidentiteins.entity.MembreComiteCertification;
import com.g1.msidentiteins.entity.Role;
import com.g1.msidentiteins.entity.StatutAffectation;
import com.g1.msidentiteins.entity.User;
import com.g1.msidentiteins.mapper.MembreComiteCertificationMapper;
import com.g1.msidentiteins.repository.MembreComiteCertificationRepository;
import com.g1.msidentiteins.web.dto.compte.FinMandatRequest;
import com.g1.msidentiteins.web.dto.compte.MembreComiteCertificationCreateRequest;
import com.g1.msidentiteins.web.dto.compte.MembreComiteCertificationResponse;
import com.g1.msidentiteins.web.dto.compte.MembreComiteCertificationUpdateRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

/**
 * {@link Role#MEMBRE_COMITE_CERT} accounts (G1, S2). The mandate end must not precede its start
 * (checked here and by a database check constraint).
 */
@Service
@Transactional
public class MembreComiteCertificationService extends AbstractUserRoleService<
        MembreComiteCertificationCreateRequest, MembreComiteCertificationUpdateRequest, MembreComiteCertificationResponse> {

    private final MembreComiteCertificationRepository membres;
    private final MembreComiteCertificationMapper mapper;

    public MembreComiteCertificationService(CompteSupport comptes,
                                            MembreComiteCertificationRepository membres,
                                            MembreComiteCertificationMapper mapper) {
        super(comptes);
        this.membres = membres;
        this.mapper = mapper;
    }

    @Override
    protected Role role() {
        return Role.MEMBRE_COMITE_CERT;
    }

    @Override
    public MembreComiteCertificationResponse create(MembreComiteCertificationCreateRequest request) {
        validateMandat(request.dateDebutMandat(), request.dateFinMandat());
        String matricule = request.matriculeAgence().trim();
        if (membres.existsByMatriculeAgence(matricule)) {
            throw CompteErrors.identifiantDejaUtilise("matricule_agence");
        }
        User user = createUser(request.compte());
        MembreComiteCertification membre = mapper.toEntity(request);
        membre.setUser(user);
        membre.setMatriculeAgence(matricule);
        if (membre.getStatutNomination() == null) {
            membre.setStatutNomination(StatutAffectation.ACTIVE);
        }
        return mapper.toResponse(membres.save(membre));
    }

    @Override
    @Transactional(readOnly = true)
    public MembreComiteCertificationResponse getById(Long id) {
        return mapper.toResponse(requireMembre(id));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<MembreComiteCertificationResponse> getAll(Pageable pageable) {
        return membres.findAllBy(pageable).map(mapper::toResponse);
    }

    @Override
    public MembreComiteCertificationResponse update(Long id, MembreComiteCertificationUpdateRequest request) {
        MembreComiteCertification membre = requireMembre(id);
        if (request.matriculeAgence() != null
                && membres.existsByMatriculeAgenceAndUserIdNot(request.matriculeAgence().trim(), id)) {
            throw CompteErrors.identifiantDejaUtilise("matricule_agence");
        }
        mapper.update(request, membre);
        if (request.matriculeAgence() != null) {
            membre.setMatriculeAgence(request.matriculeAgence().trim());
        }
        validateMandat(membre.getDateDebutMandat(), membre.getDateFinMandat());
        applyCompteUpdate(membre.getUser(), request.compte());
        return mapper.toResponse(membre);
    }

    /** Ends the mandate on the given date and marks the nomination INACTIVE. */
    public MembreComiteCertificationResponse terminerMandat(Long id, FinMandatRequest request) {
        MembreComiteCertification membre = requireMembre(id);
        validateMandat(membre.getDateDebutMandat(), request.dateFinMandat());
        membre.setDateFinMandat(request.dateFinMandat());
        membre.setStatutNomination(StatutAffectation.INACTIVE);
        comptes.touch(membre.getUser());
        return mapper.toResponse(membre);
    }

    static void validateMandat(LocalDate debut, LocalDate fin) {
        if (debut != null && fin != null && fin.isBefore(debut)) {
            throw CompteErrors.datesMandatInvalides();
        }
    }

    private MembreComiteCertification requireMembre(Long id) {
        requireUser(id);
        return membres.findWithUserByUserId(id).orElseThrow(() -> CompteErrors.compteIntrouvable(id));
    }

    @Override
    protected void deleteRoleData(Long userId) {
        membres.deleteById(userId);
    }
}
