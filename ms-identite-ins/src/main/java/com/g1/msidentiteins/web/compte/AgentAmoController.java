package com.g1.msidentiteins.web.compte;

import com.g1.msidentiteins.entity.Role;
import com.g1.msidentiteins.security.MethodSecurityConfig;
import com.g1.msidentiteins.service.compte.CompteSimpleService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** {@code AGENT_AMO} accounts (health-insurance agents, CNSS / CNOPS: identity merge / split, ms-facturation-amo). */
@RestController
@RequestMapping(ComptesApi.AGENTS_AMO)
@PreAuthorize(MethodSecurityConfig.CAN_MANAGE_ACCOUNTS)
public class AgentAmoController extends AbstractCompteSimpleController {

    public AgentAmoController(CompteSimpleService service) {
        super(service, Role.AGENT_AMO);
    }
}
