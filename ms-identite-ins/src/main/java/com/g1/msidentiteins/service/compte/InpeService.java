package com.g1.msidentiteins.service.compte;

import com.g1.msidentiteins.entity.Medecin;
import com.g1.msidentiteins.entity.Pharmacien;
import com.g1.msidentiteins.entity.Role;
import com.g1.msidentiteins.entity.User;
import com.g1.msidentiteins.repository.MedecinRepository;
import com.g1.msidentiteins.repository.PharmacienRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

/**
 * The INPE of an account, for the token claim: from its {@code medecin} row, else its
 * {@code pharmacien} row; empty for accounts with neither role. (Both rows hold the same seeded
 * value for a person with both roles, see {@link Inpe}.)
 */
@Service
@Transactional(readOnly = true)
public class InpeService {

    private final MedecinRepository medecins;
    private final PharmacienRepository pharmaciens;

    public InpeService(MedecinRepository medecins, PharmacienRepository pharmaciens) {
        this.medecins = medecins;
        this.pharmaciens = pharmaciens;
    }

    public Optional<String> of(User account) {
        if (account.hasRole(Role.MEDECIN)) {
            Optional<String> inpe = medecins.findById(account.getId()).map(Medecin::getInpe);
            if (inpe.isPresent()) {
                return inpe;
            }
        }
        if (account.hasRole(Role.PHARMACIEN)) {
            return pharmaciens.findById(account.getId()).map(Pharmacien::getInpe);
        }
        return Optional.empty();
    }
}
