package com.g1.msidentiteins.web;

import com.g1.msidentiteins.service.DgsnService;
import com.g1.msidentiteins.web.dto.DgsnVerifyResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Built-in DGSN simulator endpoint (LOT 3).
 * Exposed on both /mock-dgsn/verify (per spec) and /api/v1/ins/mock-dgsn/verify (via Gateway route).
 */
@RestController
public class DgsnMockController {

    private final DgsnService dgsnService;

    public DgsnMockController(DgsnService dgsnService) {
        this.dgsnService = dgsnService;
    }

    // Only under the service prefix: that is what the gateway routes and the /api/** security chain protects.
    @GetMapping("/api/v1/ins/mock-dgsn/verify")
    public DgsnVerifyResponse verify(@RequestParam(name = "cnie") String cnie) {
        return dgsnService.verifyCnie(cnie);
    }
}
