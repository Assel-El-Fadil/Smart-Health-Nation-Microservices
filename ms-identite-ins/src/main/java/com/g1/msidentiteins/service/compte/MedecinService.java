package com.g1.msidentiteins.service.compte;

import com.g1.msidentiteins.entity.AffectationEtablissement;
import com.g1.msidentiteins.entity.Medecin;
import com.g1.msidentiteins.entity.Role;
import com.g1.msidentiteins.entity.User;
import com.g1.msidentiteins.mapper.MedecinMapper;
import com.g1.msidentiteins.repository.MedecinRepository;
import com.g1.msidentiteins.web.dto.compte.MedecinCreateRequest;
import com.g1.msidentiteins.web.dto.compte.MedecinResponse;
import com.g1.msidentiteins.web.dto.compte.MedecinUpdateRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Map;

/** {@link Role#MEDECIN} accounts (G5), with any number of établissement affectations. */
@Service
@Transactional
public class MedecinService extends AbstractUserRoleService<MedecinCreateRequest, MedecinUpdateRequest, MedecinResponse> {

    private final MedecinRepository medecins;
    private final MedecinMapper mapper;
    private final AffectationEtablissementService affectations;

    public MedecinService(CompteSupport comptes, MedecinRepository medecins, MedecinMapper mapper,
                          AffectationEtablissementService affectations) {
        super(comptes);
        this.medecins = medecins;
        this.mapper = mapper;
        this.affectations = affectations;
    }

    @Override
    protected Role role() {
        return Role.MEDECIN;
    }

    @Override
    public MedecinResponse create(MedecinCreateRequest request) {
        String numeroOrdre = blankToNull(request.numeroOrdre());
        if (numeroOrdre != null && medecins.existsByNumeroOrdre(numeroOrdre)) {
            throw CompteErrors.identifiantDejaUtilise("numero_ordre");
        }
        User user = createUser(request.compte());
        Medecin medecin = mapper.toEntity(request);
        medecin.setUser(user);
        medecin.setInpe(Inpe.of(user.getId()));
        medecin.setNumeroOrdre(numeroOrdre);
        medecin = medecins.save(medecin);
        List<AffectationEtablissement> created = affectations.addAll(user, role(), request.affectations());
        return mapper.toResponse(medecin, created);
    }

    @Override
    @Transactional(readOnly = true)
    public MedecinResponse getById(Long id) {
        return mapper.toResponse(requireMedecin(id), affectations.ofUser(role(), id));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<MedecinResponse> getAll(Pageable pageable) {
        Page<Medecin> page = medecins.findAllBy(pageable);
        Map<Long, List<AffectationEtablissement>> byUser =
                affectations.byUser(role(), page.map(Medecin::getUserId).getContent());
        return page.map(m -> mapper.toResponse(m, byUser.getOrDefault(m.getUserId(), List.of())));
    }

    @Override
    public MedecinResponse update(Long id, MedecinUpdateRequest request) {
        Medecin medecin = requireMedecin(id);
        String numeroOrdre = blankToNull(request.numeroOrdre());
        if (numeroOrdre != null && medecins.existsByNumeroOrdreAndUserIdNot(numeroOrdre, id)) {
            throw CompteErrors.identifiantDejaUtilise("numero_ordre");
        }
        mapper.update(request, medecin);
        if (numeroOrdre != null) {
            medecin.setNumeroOrdre(numeroOrdre);
        }
        applyCompteUpdate(medecin.getUser(), request.compte());
        return mapper.toResponse(medecin, affectations.ofUser(role(), id));
    }

    private Medecin requireMedecin(Long id) {
        requireUser(id);
        return medecins.findWithUserByUserId(id).orElseThrow(() -> CompteErrors.compteIntrouvable(id));
    }

    private static String blankToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    @Override
    protected void deleteRoleData(Long userId) {
        medecins.deleteById(userId);
        affectations.deleteAll(role(), userId);
    }
}
