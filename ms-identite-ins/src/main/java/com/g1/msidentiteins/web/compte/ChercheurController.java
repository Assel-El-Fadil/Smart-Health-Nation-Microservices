package com.g1.msidentiteins.web.compte;

import com.g1.msidentiteins.entity.Role;
import com.g1.msidentiteins.security.MethodSecurityConfig;
import com.g1.msidentiteins.service.compte.CompteSimpleService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** {@code CHERCHEUR} accounts (researcher profile lives in ms-recherche, linked by the account id). */
@RestController
@RequestMapping(ComptesApi.CHERCHEURS)
@PreAuthorize(MethodSecurityConfig.CAN_MANAGE_ACCOUNTS)
public class ChercheurController extends AbstractCompteSimpleController {

    public ChercheurController(CompteSimpleService service) {
        super(service, Role.CHERCHEUR);
    }
}
