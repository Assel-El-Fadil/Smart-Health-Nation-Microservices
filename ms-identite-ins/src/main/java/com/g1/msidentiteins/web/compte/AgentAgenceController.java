package com.g1.msidentiteins.web.compte;

import com.g1.msidentiteins.security.MethodSecurityConfig;
import com.g1.msidentiteins.service.compte.AgentAgenceService;
import com.g1.msidentiteins.web.dto.compte.AgentAgenceCreateRequest;
import com.g1.msidentiteins.web.dto.compte.AgentAgenceResponse;
import com.g1.msidentiteins.web.dto.compte.AgentAgenceUpdateRequest;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** {@code AGENT_AGENCE} accounts. */
@RestController
@RequestMapping(ComptesApi.AGENTS_AGENCE)
@PreAuthorize(MethodSecurityConfig.CAN_MANAGE_ACCOUNTS)
public class AgentAgenceController extends AbstractCompteController<AgentAgenceCreateRequest, AgentAgenceUpdateRequest, AgentAgenceResponse> {

    public AgentAgenceController(AgentAgenceService service) {
        super(service, response -> response.compte().id());
    }
}
