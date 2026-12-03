package com.g1.msidentiteins.web.compte;

import com.g1.msidentiteins.security.MethodSecurityConfig;
import com.g1.msidentiteins.service.compte.AnalysteCertService;
import com.g1.msidentiteins.web.dto.compte.AnalysteCertCreateRequest;
import com.g1.msidentiteins.web.dto.compte.AnalysteCertResponse;
import com.g1.msidentiteins.web.dto.compte.AnalysteCertUpdateRequest;
import com.g1.msidentiteins.web.dto.compte.ChangementEquipeRequest;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** {@code ANALYSTE_CERT} accounts. Extra: {@code PUT /{id}/equipe} moves the analyst to another team. */
@RestController
@RequestMapping(ComptesApi.ANALYSTES_CERT)
@PreAuthorize(MethodSecurityConfig.CAN_MANAGE_ACCOUNTS)
public class AnalysteCertController extends AbstractCompteController<AnalysteCertCreateRequest, AnalysteCertUpdateRequest, AnalysteCertResponse> {

    private final AnalysteCertService service;

    public AnalysteCertController(AnalysteCertService service) {
        super(service, response -> response.compte().id());
        this.service = service;
    }

    /** Moves the analyst to another CERT team. */
    @PutMapping("/{id}/equipe")
    public AnalysteCertResponse changerEquipe(@PathVariable Long id, @Valid @RequestBody ChangementEquipeRequest request) {
        return service.changerEquipe(id, request);
    }
}
