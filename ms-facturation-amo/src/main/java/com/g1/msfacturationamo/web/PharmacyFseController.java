package com.g1.msfacturationamo.web;

import com.g1.msfacturationamo.service.PostFsePharmacyService;
import com.g1.msfacturationamo.web.dto.PharmacyDispensationRequest;
import com.g1.msfacturationamo.web.dto.PharmacyFseResponse;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Pharmacy dispensation endpoint; creation and idempotent replay both answer 200, no Location. */
@RestController
@RequestMapping("/api/v1/fse")
public class PharmacyFseController {

    private final PostFsePharmacyService service;

    public PharmacyFseController(PostFsePharmacyService service) {
        this.service = service;
    }

    @PostMapping("/pharmacy")
    public ResponseEntity<PharmacyFseResponse> submit(
            @Valid @RequestBody PharmacyDispensationRequest request,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        return ResponseEntity.ok(service.submit(request, idempotencyKey));
    }
}
