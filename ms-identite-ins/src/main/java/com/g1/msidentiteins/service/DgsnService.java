package com.g1.msidentiteins.service;

import com.g1.msidentiteins.entity.DgsnCitizen;
import com.g1.msidentiteins.entity.DgsnVerificationStatus;
import com.g1.msidentiteins.repository.DgsnCitizenRepository;
import com.g1.msidentiteins.web.ApiException;
import com.g1.msidentiteins.web.dto.DgsnVerifyResponse;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

/**
 * Built-in DGSN civil-identity simulator (Convention tripartite Santé-DGSN-CNDP).
 */
@Service
@Transactional(readOnly = true)
public class DgsnService {

    private final DgsnCitizenRepository dgsnCitizenRepository;

    public DgsnService(DgsnCitizenRepository dgsnCitizenRepository) {
        this.dgsnCitizenRepository = dgsnCitizenRepository;
    }

    public DgsnVerifyResponse verifyCnie(String rawCnie) {
        if (rawCnie == null || rawCnie.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_CNIE", "Le paramètre 'cnie' est obligatoire.");
        }
        String normalizedCnie = rawCnie.trim().toUpperCase(Locale.ROOT);

        return dgsnCitizenRepository.findById(normalizedCnie)
                .map(citizen -> toResponse(normalizedCnie, citizen))
                .orElseGet(() -> new DgsnVerifyResponse(
                        normalizedCnie,
                        DgsnVerificationStatus.NOT_FOUND,
                        null,
                        null,
                        null,
                        null,
                        "CNIE introuvable dans le référentiel simulé DGSN."
                ));
    }

    private DgsnVerifyResponse toResponse(String cnie, DgsnCitizen citizen) {
        if (citizen.getStatus() == DgsnVerificationStatus.STOLEN) {
            return new DgsnVerifyResponse(
                    cnie,
                    DgsnVerificationStatus.STOLEN,
                    citizen.getNom(),
                    citizen.getPrenom(),
                    citizen.getDateNaissance(),
                    citizen.getSexe(),
                    "ALERTE DGSN : CNIE déclarée volée ou révoquée. Vérification physique renforcée requise."
            );
        }
        if (citizen.getStatus() == DgsnVerificationStatus.NOT_FOUND) {
            return new DgsnVerifyResponse(
                    cnie,
                    DgsnVerificationStatus.NOT_FOUND,
                    null,
                    null,
                    null,
                    null,
                    "CNIE introuvable dans le référentiel simulé DGSN."
            );
        }
        return new DgsnVerifyResponse(
                cnie,
                DgsnVerificationStatus.VALID,
                citizen.getNom(),
                citizen.getPrenom(),
                citizen.getDateNaissance(),
                citizen.getSexe(),
                "Identité vérifiée et qualifiée auprès du simulateur DGSN."
        );
    }
}
