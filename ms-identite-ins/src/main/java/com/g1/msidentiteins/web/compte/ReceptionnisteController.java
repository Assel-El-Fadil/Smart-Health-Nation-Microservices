package com.g1.msidentiteins.web.compte;

import com.g1.msidentiteins.entity.Role;
import com.g1.msidentiteins.security.MethodSecurityConfig;
import com.g1.msidentiteins.service.compte.AffectationEtablissementService;
import com.g1.msidentiteins.service.compte.ReceptionnisteService;
import com.g1.msidentiteins.web.dto.compte.ReceptionnisteCreateRequest;
import com.g1.msidentiteins.web.dto.compte.ReceptionnisteResponse;
import com.g1.msidentiteins.web.dto.compte.ReceptionnisteUpdateRequest;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** {@code RECEPTIONNISTE} accounts: one ACTIVE établissement affectation at most. */
@RestController
@RequestMapping(ComptesApi.RECEPTIONNISTES)
@PreAuthorize(MethodSecurityConfig.CAN_MANAGE_ACCOUNTS)
public class ReceptionnisteController extends AbstractCompteAvecAffectationsController<ReceptionnisteCreateRequest, ReceptionnisteUpdateRequest, ReceptionnisteResponse> {

    public ReceptionnisteController(ReceptionnisteService service, AffectationEtablissementService affectations) {
        super(service, response -> response.compte().id(), affectations, Role.RECEPTIONNISTE);
    }
}
