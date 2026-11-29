package com.g1.msidentiteins.web.compte;

import com.g1.msidentiteins.entity.Role;
import com.g1.msidentiteins.security.MethodSecurityConfig;
import com.g1.msidentiteins.service.compte.AffectationEtablissementService;
import com.g1.msidentiteins.service.compte.DeclarantHopitalService;
import com.g1.msidentiteins.web.dto.compte.DeclarantHopitalCreateRequest;
import com.g1.msidentiteins.web.dto.compte.DeclarantHopitalResponse;
import com.g1.msidentiteins.web.dto.compte.DeclarantHopitalUpdateRequest;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** {@code DECLARANT_HOPITAL} accounts with their établissement affectations (service DSI / RSSI / SOC_LOCAL). */
@RestController
@RequestMapping(ComptesApi.DECLARANTS_HOPITAL)
@PreAuthorize(MethodSecurityConfig.CAN_MANAGE_ACCOUNTS)
public class DeclarantHopitalController extends AbstractCompteAvecAffectationsController<DeclarantHopitalCreateRequest, DeclarantHopitalUpdateRequest, DeclarantHopitalResponse> {

    public DeclarantHopitalController(DeclarantHopitalService service, AffectationEtablissementService affectations) {
        super(service, response -> response.compte().id(), affectations, Role.DECLARANT_HOPITAL);
    }
}
