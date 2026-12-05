package com.g1.msidentiteins.web.compte;

import com.g1.msidentiteins.entity.Role;
import com.g1.msidentiteins.security.MethodSecurityConfig;
import com.g1.msidentiteins.service.compte.CompteSimpleService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** {@code COMITE_RECHERCHE} accounts (Hub ethics committee; no profile in ms-recherche). */
@RestController
@RequestMapping(ComptesApi.MEMBRES_COMITE_RECHERCHE)
@PreAuthorize(MethodSecurityConfig.CAN_MANAGE_ACCOUNTS)
public class MembreComiteRechercheController extends AbstractCompteSimpleController {

    public MembreComiteRechercheController(CompteSimpleService service) {
        super(service, Role.COMITE_RECHERCHE);
    }
}
