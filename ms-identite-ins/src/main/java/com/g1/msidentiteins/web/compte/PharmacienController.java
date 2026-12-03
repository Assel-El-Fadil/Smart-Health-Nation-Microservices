package com.g1.msidentiteins.web.compte;

import com.g1.msidentiteins.entity.Role;
import com.g1.msidentiteins.security.MethodSecurityConfig;
import com.g1.msidentiteins.service.compte.CompteSimpleService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** {@code PHARMACIEN} accounts (professional profile owned by G3). */
@RestController
@RequestMapping(ComptesApi.PHARMACIENS)
@PreAuthorize(MethodSecurityConfig.CAN_MANAGE_ACCOUNTS)
public class PharmacienController extends AbstractCompteSimpleController {

    public PharmacienController(CompteSimpleService service) {
        super(service, Role.PHARMACIEN);
    }
}
