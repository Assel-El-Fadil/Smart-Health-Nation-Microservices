package com.g1.msidentiteins.web;

import com.g1.msidentiteins.security.ActorContext;
import com.g1.msidentiteins.service.ConsentService;
import com.g1.msidentiteins.web.dto.ConsentResponse;
import com.g1.msidentiteins.web.dto.ConsentUpdateRequest;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * G1 fallback consent endpoints (Loi 09-08) owned by LOT 3.
 */
@RestController
@RequestMapping("/api/v1/ins")
public class ConsentController {

    private final ConsentService consentService;

    public ConsentController(ConsentService consentService) {
        this.consentService = consentService;
    }

    @GetMapping("/{ins}/consent")
    public ConsentResponse getConsent(
            @PathVariable String ins,
            @AuthenticationPrincipal ActorContext actor) {
        return consentService.getConsent(ins, actor);
    }

    @PutMapping("/{ins}/consent")
    public ConsentResponse updateConsent(
            @PathVariable String ins,
            @Valid @RequestBody ConsentUpdateRequest request,
            @AuthenticationPrincipal ActorContext actor) {
        return consentService.updateConsent(ins, request, actor);
    }
}
