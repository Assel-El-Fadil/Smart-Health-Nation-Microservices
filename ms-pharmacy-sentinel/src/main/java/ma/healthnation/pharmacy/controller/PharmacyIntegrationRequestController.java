package ma.healthnation.pharmacy.controller;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.UUID;

import jakarta.validation.Valid;
import ma.healthnation.pharmacy.config.PharmacyIntegrationSettings;
import ma.healthnation.pharmacy.dto.PharmacyIntegrationRequest;
import ma.healthnation.pharmacy.service.PrivatePharmacyApplicationService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** Receives the Citizen Layer's private pharmacy application without provisioning accounts or offices. */
@RestController
@RequestMapping("/api/v1/sentinel/pharmacy-integration-requests")
public class PharmacyIntegrationRequestController {
    private final PrivatePharmacyApplicationService service;
    private final PharmacyIntegrationSettings settings;

    public PharmacyIntegrationRequestController(PrivatePharmacyApplicationService service,
                                                PharmacyIntegrationSettings settings) {
        this.service = service;
        this.settings = settings;
    }

    @PostMapping
    public ResponseEntity<PrivatePharmacyApplicationService.Acceptance> submit(
            @RequestHeader(name = "Idempotency-Key", required = false) String idempotencyKey,
            @RequestHeader(name = "X-Pharmacy-Integration-Token", required = false) String integrationToken,
            @Valid @RequestBody PharmacyIntegrationRequest request) {
        authenticate(integrationToken);
        verifyIdempotencyKey(idempotencyKey, request.externalRequestId());
        return ResponseEntity.accepted().body(service.receive(request));
    }

    private void authenticate(String presented) {
        String expected = settings.apiTokenOrEmpty();
        boolean matches = presented != null && !presented.isBlank() && MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8), presented.getBytes(StandardCharsets.UTF_8));
        System.err.printf("INTEGRATION_AUTH presented=%s presentedLen=%d expectedLen=%d matches=%s%n",
                presented != null, presented == null ? 0 : presented.length(), expected.length(), matches);
        if (expected.isBlank()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Pharmacy integration endpoint is not configured.");
        }
        if (!matches) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid integration token.");
        }
    }

    private void verifyIdempotencyKey(String idempotencyKey, UUID externalRequestId) {
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Idempotency-Key is required.");
        }
        try {
            if (!UUID.fromString(idempotencyKey.strip()).equals(externalRequestId)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Idempotency-Key must match externalRequestId.");
            }
        } catch (IllegalArgumentException failure) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Idempotency-Key must be a UUID matching externalRequestId.");
        }
    }
}
