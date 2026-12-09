package com.g1.msidentiteins.web.compte;

import com.g1.msidentiteins.security.MethodSecurityConfig;
import com.g1.msidentiteins.service.compte.PharmacienService;
import com.g1.msidentiteins.web.dto.compte.CompteCreateRequest;
import com.g1.msidentiteins.web.dto.compte.CompteUpdateRequest;
import com.g1.msidentiteins.web.dto.compte.PharmacienResponse;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * {@code PHARMACIEN} accounts (professional profile owned by G3). Requests are the plain account
 * fields; responses are {@code {"compte": {...}, "inpe": "..."}} with the seeded INPE.
 */
@RestController
@RequestMapping(ComptesApi.PHARMACIENS)
@PreAuthorize(MethodSecurityConfig.CAN_MANAGE_ACCOUNTS)
public class PharmacienController extends AbstractCompteController<CompteCreateRequest, CompteUpdateRequest, PharmacienResponse> {

    public PharmacienController(PharmacienService service) {
        super(service, response -> response.compte().id());
    }

    /** Also open to the pharmacist-creation scope (G2 Sentinel), which may only create brand-new accounts. */
    @Override
    @PreAuthorize(MethodSecurityConfig.CAN_CREATE_PHARMACISTS) // method level wins over the class-level rule
    public ResponseEntity<PharmacienResponse> create(@Valid @RequestBody CompteCreateRequest request) {
        return super.create(request);
    }
}
