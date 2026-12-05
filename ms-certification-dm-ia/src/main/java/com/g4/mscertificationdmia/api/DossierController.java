package com.g4.mscertificationdmia.api;

import com.g4.mscertificationdmia.api.dto.DossierResponse;
import com.g4.mscertificationdmia.api.dto.OpenDossierRequest;
import com.g4.mscertificationdmia.security.BearerTokens;
import com.g4.mscertificationdmia.security.CurrentUser;
import com.g4.mscertificationdmia.service.DossierService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/certification")
public class DossierController {

    private final DossierService service;

    public DossierController(DossierService service) {
        this.service = service;
    }

    @PostMapping("/dossiers")
    @PreAuthorize("hasRole('CHERCHEUR')")
    public ResponseEntity<DossierResponse> open(@Valid @RequestBody OpenDossierRequest request) {
        var dossier = service.open(request.aiId(), CurrentUser.current(), BearerTokens.current());
        return ResponseEntity.status(HttpStatus.CREATED).body(DossierResponse.from(dossier));
    }
}
