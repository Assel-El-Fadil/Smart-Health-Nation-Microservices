package com.g1.msidentiteins.web.compte;

import com.g1.msidentiteins.security.MethodSecurityConfig;
import com.g1.msidentiteins.service.compte.MembreComiteCertificationService;
import com.g1.msidentiteins.web.dto.compte.FinMandatRequest;
import com.g1.msidentiteins.web.dto.compte.MembreComiteCertificationCreateRequest;
import com.g1.msidentiteins.web.dto.compte.MembreComiteCertificationResponse;
import com.g1.msidentiteins.web.dto.compte.MembreComiteCertificationUpdateRequest;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** {@code MEMBRE_COMITE_CERT} accounts. Extra: {@code POST /{id}/fin-mandat} ends the mandate. */
@RestController
@RequestMapping(ComptesApi.MEMBRES_COMITE_CERTIFICATION)
@PreAuthorize(MethodSecurityConfig.CAN_MANAGE_ACCOUNTS)
public class MembreComiteCertificationController extends AbstractCompteController<
        MembreComiteCertificationCreateRequest, MembreComiteCertificationUpdateRequest, MembreComiteCertificationResponse> {

    private final MembreComiteCertificationService service;

    public MembreComiteCertificationController(MembreComiteCertificationService service) {
        super(service, response -> response.compte().id());
        this.service = service;
    }

    /** Ends the mandate on the given date (not before its start) and marks the nomination INACTIVE. */
    @PostMapping("/{id}/fin-mandat")
    public MembreComiteCertificationResponse terminerMandat(@PathVariable Long id,
                                                            @Valid @RequestBody FinMandatRequest request) {
        return service.terminerMandat(id, request);
    }
}
