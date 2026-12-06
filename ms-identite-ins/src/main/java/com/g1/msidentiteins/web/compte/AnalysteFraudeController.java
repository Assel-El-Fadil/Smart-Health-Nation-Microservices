package com.g1.msidentiteins.web.compte;

import com.g1.msidentiteins.entity.Role;
import com.g1.msidentiteins.security.MethodSecurityConfig;
import com.g1.msidentiteins.service.compte.CompteSimpleService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** {@code ANALYSTE_FRAUDE} accounts (AMO fraud analysts; what they may see is decided by ms-ia-fraude). */
@RestController
@RequestMapping(ComptesApi.ANALYSTES_FRAUDE)
@PreAuthorize(MethodSecurityConfig.CAN_MANAGE_ACCOUNTS)
public class AnalysteFraudeController extends AbstractCompteSimpleController {

    public AnalysteFraudeController(CompteSimpleService service) {
        super(service, Role.ANALYSTE_FRAUDE);
    }
}
