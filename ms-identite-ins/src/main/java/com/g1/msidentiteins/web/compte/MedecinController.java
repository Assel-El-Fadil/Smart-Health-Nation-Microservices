package com.g1.msidentiteins.web.compte;

import com.g1.msidentiteins.entity.Role;
import com.g1.msidentiteins.security.MethodSecurityConfig;
import com.g1.msidentiteins.service.compte.AffectationEtablissementService;
import com.g1.msidentiteins.service.compte.MedecinService;
import com.g1.msidentiteins.web.dto.compte.MedecinCreateRequest;
import com.g1.msidentiteins.web.dto.compte.MedecinResponse;
import com.g1.msidentiteins.web.dto.compte.MedecinUpdateRequest;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** {@code MEDECIN} accounts with their établissement affectations. */
@RestController
@RequestMapping(ComptesApi.MEDECINS)
@PreAuthorize(MethodSecurityConfig.CAN_MANAGE_ACCOUNTS)
public class MedecinController extends AbstractCompteAvecAffectationsController<MedecinCreateRequest, MedecinUpdateRequest, MedecinResponse> {

    public MedecinController(MedecinService service, AffectationEtablissementService affectations) {
        super(service, response -> response.compte().id(), affectations, Role.MEDECIN);
    }
}
