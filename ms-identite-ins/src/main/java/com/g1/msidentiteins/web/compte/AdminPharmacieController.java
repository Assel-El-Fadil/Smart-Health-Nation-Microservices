package com.g1.msidentiteins.web.compte;

import com.g1.msidentiteins.entity.Role;
import com.g1.msidentiteins.security.MethodSecurityConfig;
import com.g1.msidentiteins.service.compte.CompteSimpleService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** {@code ADMIN_PHARMACIE} accounts (pharmacy administrators; any pharmacy data stays with the owning group, linked by the account id). */
@RestController
@RequestMapping(ComptesApi.ADMINS_PHARMACIE)
@PreAuthorize(MethodSecurityConfig.CAN_MANAGE_ACCOUNTS)
public class AdminPharmacieController extends AbstractCompteSimpleController {

    public AdminPharmacieController(CompteSimpleService service) {
        super(service, Role.ADMIN_PHARMACIE);
    }
}
