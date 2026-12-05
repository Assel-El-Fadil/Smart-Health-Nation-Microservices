package ma.healthnation.pharmacy.controller;

import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import ma.healthnation.pharmacy.dto.MedicationRequest;
import ma.healthnation.pharmacy.entity.MedicationEntity;
import ma.healthnation.pharmacy.service.MedicationService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/sentinel/medications")
class MedicationController {
    private final MedicationService service;

    MedicationController(MedicationService service) {
        this.service = service;
    }

    @GetMapping
    List<MedicationEntity> search(@AuthenticationPrincipal Jwt jwt,
                                  @RequestParam(required = false) String code,
                                  @RequestParam(required = false) String q,
                                  @RequestParam(required = false) String productClass,
                                  @RequestParam(required = false) Boolean ordonnanceRequise,
                                  @RequestParam(required = false) Boolean active) {
        PharmacyController.requireAdmin(jwt);
        return service.search(code, q, productClass, ordonnanceRequise, active);
    }

    @GetMapping("/reference")
    MedicationEntity reference(@AuthenticationPrincipal Jwt jwt,
                                @RequestParam @NotBlank @Size(max = 255) String system,
                                @RequestParam @NotBlank @Size(max = 128) String code) {
        List<String> roles = jwt == null ? null : jwt.getClaimAsStringList("roles");
        if (roles == null || (!roles.contains("PHARMACIEN") && !roles.contains("ADMIN_PHARMACIE"))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Compte pharmacie requis.");
        }
        return service.findByReference(system, code);
    }

    @GetMapping("/{id}")
    MedicationEntity find(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        PharmacyController.requireAdmin(jwt);
        return service.find(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    MedicationEntity create(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody MedicationRequest request) {
        PharmacyController.requireAdmin(jwt);
        return service.create(request);
    }

    @PutMapping("/{id}")
    MedicationEntity update(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
                            @Valid @RequestBody MedicationRequest request) {
        PharmacyController.requireAdmin(jwt);
        return service.update(id, request);
    }

    @PutMapping("/{id}/deactivation")
    MedicationEntity deactivate(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        PharmacyController.requireAdmin(jwt);
        return service.deactivate(id);
    }

    @ExceptionHandler(ResponseStatusException.class)
    ProblemDetail businessError(ResponseStatusException error) {
        return ProblemDetail.forStatusAndDetail(error.getStatusCode(), error.getReason());
    }
}
