package com.g1.msidentiteins.service.compte;

import com.g1.msidentiteins.entity.ComptePatient;
import com.g1.msidentiteins.entity.IdentityStatus;
import com.g1.msidentiteins.entity.Patient;
import com.g1.msidentiteins.entity.Role;
import com.g1.msidentiteins.entity.User;
import com.g1.msidentiteins.mapper.CompteMapper;
import com.g1.msidentiteins.repository.ComptePatientRepository;
import com.g1.msidentiteins.repository.PatientRepository;
import com.g1.msidentiteins.web.dto.compte.CompteCreateRequest;
import com.g1.msidentiteins.web.dto.compte.CompteUpdateRequest;
import com.g1.msidentiteins.web.dto.compte.ComptePatientCreateRequest;
import com.g1.msidentiteins.web.dto.compte.ComptePatientResponse;
import com.g1.msidentiteins.web.dto.compte.ComptePatientUpdateRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

/**
 * {@link Role#PATIENT} accounts: the login account of a person who has an MPI identity, so they can
 * log in with CIN + one-time password like everyone else and get the {@code ins} token claim.
 * <ul>
 *     <li>creation: from an existing identity's INS; name and CIN are copied from the identity (its
 *     CNIE), which must not be merged (use the surviving INS) and must have a CNIE. One account per
 *     identity. A person who already has an account (same CIN) gets the PATIENT role added;</li>
 *     <li>update: e-mail and phone only. A receptionist may only change accounts whose sole role is
 *     PATIENT; changing a doctor's e-mail would hand over their login;</li>
 *     <li>delete: removes the PATIENT role (deactivates the account if it was its last role).</li>
 * </ul>
 * Allowed callers (controller): SUPER_ADMIN, the back-office client, RECEPTIONNISTE.
 */
@Service
@Transactional
public class ComptePatientService extends AbstractUserRoleService<ComptePatientCreateRequest, ComptePatientUpdateRequest, ComptePatientResponse> {

    private final ComptePatientRepository comptesPatient;
    private final PatientRepository patients;
    private final PatientInsService insService;
    private final CompteMapper compteMapper;
    private final CurrentActor currentActor;

    public ComptePatientService(CompteSupport comptes, ComptePatientRepository comptesPatient, PatientRepository patients,
                                PatientInsService insService, CompteMapper compteMapper, CurrentActor currentActor) {
        super(comptes);
        this.comptesPatient = comptesPatient;
        this.patients = patients;
        this.insService = insService;
        this.compteMapper = compteMapper;
        this.currentActor = currentActor;
    }

    @Override
    protected Role role() {
        return Role.PATIENT;
    }

    @Override
    public ComptePatientResponse create(ComptePatientCreateRequest request) {
        String ins = request.ins().trim().toUpperCase(Locale.ROOT);
        Patient identity = patients.findByIns(ins).orElseThrow(() -> CompteErrors.identiteIntrouvable(ins));
        if (identity.getStatut() == IdentityStatus.FUSIONNEE) {
            throw CompteErrors.identiteFusionnee(ins, insService.currentIns(identity));
        }
        if (identity.getCnie() == null || identity.getCnie().isBlank()) {
            throw CompteErrors.identiteSansCnie(ins);
        }
        if (comptesPatient.existsByPatientId(identity.getId())) {
            throw CompteErrors.identiteDejaLiee(ins);
        }
        User user = createUser(new CompteCreateRequest(
                identity.getNom(), identity.getPrenom(), identity.getCnie(), request.email(), request.telephone()));
        ComptePatient compte = new ComptePatient();
        compte.setUser(user);
        compte.setPatient(identity);
        return toResponse(comptesPatient.save(compte));
    }

    @Override
    @Transactional(readOnly = true)
    public ComptePatientResponse getById(Long id) {
        return toResponse(requireComptePatient(id));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ComptePatientResponse> getAll(Pageable pageable) {
        return comptesPatient.findAllBy(pageable).map(this::toResponse);
    }

    @Override
    public ComptePatientResponse update(Long id, ComptePatientUpdateRequest request) {
        ComptePatient compte = requireComptePatient(id);
        User user = compte.getUser();
        if (!currentActor.canManageAllAccounts() && user.getRoles().size() > 1) {
            throw CompteErrors.compteReserveAuxAdministrateurs();
        }
        applyCompteUpdate(user, request == null ? null
                : new CompteUpdateRequest(null, null, null, request.email(), request.telephone()));
        return toResponse(compte);
    }

    private ComptePatient requireComptePatient(Long id) {
        requireUser(id);
        return comptesPatient.findWithUserByUserId(id).orElseThrow(() -> CompteErrors.compteIntrouvable(id));
    }

    private ComptePatientResponse toResponse(ComptePatient compte) {
        return new ComptePatientResponse(compteMapper.toResponse(compte.getUser()), insService.currentIns(compte.getPatient()));
    }

    @Override
    protected void deleteRoleData(Long userId) {
        comptesPatient.deleteById(userId);
    }
}
