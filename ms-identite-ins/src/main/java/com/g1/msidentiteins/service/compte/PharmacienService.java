package com.g1.msidentiteins.service.compte;

import com.g1.msidentiteins.entity.Pharmacien;
import com.g1.msidentiteins.entity.Role;
import com.g1.msidentiteins.entity.User;
import com.g1.msidentiteins.mapper.PharmacienMapper;
import com.g1.msidentiteins.repository.PharmacienRepository;
import com.g1.msidentiteins.web.dto.compte.CompteCreateRequest;
import com.g1.msidentiteins.web.dto.compte.CompteUpdateRequest;
import com.g1.msidentiteins.web.dto.compte.PharmacienResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * {@link Role#PHARMACIEN} accounts: the common account fields (request unchanged) plus a seeded
 * INPE generated at creation ({@link Inpe}). The professional profile itself is owned by G3.
 */
@Service
@Transactional
public class PharmacienService extends AbstractUserRoleService<CompteCreateRequest, CompteUpdateRequest, PharmacienResponse> {

    private final PharmacienRepository pharmaciens;
    private final PharmacienMapper mapper;

    public PharmacienService(CompteSupport comptes, PharmacienRepository pharmaciens, PharmacienMapper mapper) {
        super(comptes);
        this.pharmaciens = pharmaciens;
        this.mapper = mapper;
    }

    @Override
    protected Role role() {
        return Role.PHARMACIEN;
    }

    @Override
    public PharmacienResponse create(CompteCreateRequest request) {
        User user = createUser(request);
        Pharmacien pharmacien = new Pharmacien();
        pharmacien.setUser(user);
        pharmacien.setInpe(Inpe.of(user.getId()));
        return mapper.toResponse(pharmaciens.save(pharmacien));
    }

    @Override
    @Transactional(readOnly = true)
    public PharmacienResponse getById(Long id) {
        return mapper.toResponse(requirePharmacien(id));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<PharmacienResponse> getAll(Pageable pageable) {
        return pharmaciens.findAllBy(pageable).map(mapper::toResponse);
    }

    @Override
    public PharmacienResponse update(Long id, CompteUpdateRequest request) {
        Pharmacien pharmacien = requirePharmacien(id);
        applyCompteUpdate(pharmacien.getUser(), request);
        return mapper.toResponse(pharmacien);
    }

    private Pharmacien requirePharmacien(Long id) {
        requireUser(id);
        return pharmaciens.findWithUserByUserId(id).orElseThrow(() -> CompteErrors.compteIntrouvable(id));
    }

    @Override
    protected void deleteRoleData(Long userId) {
        pharmaciens.deleteById(userId);
    }
}
