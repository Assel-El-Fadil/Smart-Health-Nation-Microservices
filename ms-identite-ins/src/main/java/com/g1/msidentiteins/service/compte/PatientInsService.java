package com.g1.msidentiteins.service.compte;

import com.g1.msidentiteins.entity.ComptePatient;
import com.g1.msidentiteins.entity.IdentityStatus;
import com.g1.msidentiteins.entity.Patient;
import com.g1.msidentiteins.entity.Role;
import com.g1.msidentiteins.entity.User;
import com.g1.msidentiteins.repository.ComptePatientRepository;
import com.g1.msidentiteins.repository.PatientRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/**
 * The INS of a PATIENT account, for the token claim {@code ins} and the account responses: the INS
 * of the linked MPI identity or, if that identity was merged (FUSIONNEE), of the identity it was
 * merged into (followed up to {@value #MAX_MERGE_HOPS} times). Resolved at every token issuance, so a
 * merge done after the account was created is reflected at the next login or refresh.
 */
@Service
@Transactional(readOnly = true)
public class PatientInsService {

    static final int MAX_MERGE_HOPS = 5;

    private final ComptePatientRepository comptes;
    private final PatientRepository patients;

    public PatientInsService(ComptePatientRepository comptes, PatientRepository patients) {
        this.comptes = comptes;
        this.patients = patients;
    }

    /** The current INS of the account's identity; empty if the account has no PATIENT role or no link. */
    public Optional<String> of(User account) {
        if (!account.hasRole(Role.PATIENT)) {
            return Optional.empty();
        }
        return comptes.findWithPatientByUserId(account.getId()).map(ComptePatient::getPatient).map(this::currentIns);
    }

    /**
     * The INS to use for this identity today: itself, or the end of its merge chain. A broken chain
     * (target missing, cycle, too long) stops at the last identity found.
     */
    public String currentIns(Patient identity) {
        Patient current = identity;
        Set<String> seen = new HashSet<>();
        seen.add(normalise(current.getIns()));
        for (int hop = 0; hop < MAX_MERGE_HOPS; hop++) {
            String next = current.getMergedIntoIns();
            if (current.getStatut() != IdentityStatus.FUSIONNEE || next == null || next.isBlank()
                    || !seen.add(normalise(next))) {
                break;
            }
            Optional<Patient> target = patients.findByIns(normalise(next));
            if (target.isEmpty()) {
                break;
            }
            current = target.get();
        }
        return current.getIns();
    }

    private static String normalise(String ins) {
        return ins.trim().toUpperCase(Locale.ROOT);
    }
}
