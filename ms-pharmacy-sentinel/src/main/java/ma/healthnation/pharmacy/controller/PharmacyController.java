package ma.healthnation.pharmacy.controller;

import java.util.List;

import jakarta.validation.Valid;
import ma.healthnation.pharmacy.dto.PharmacyDto;
import ma.healthnation.pharmacy.entity.PharmacyEntity;
import ma.healthnation.pharmacy.service.PharmacyService;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/sentinel/pharmacies")
public class PharmacyController {
    private final PharmacyService service;

    public PharmacyController(PharmacyService service) {
        this.service = service;
    }

    @GetMapping
    public List<PharmacyEntity> list(@AuthenticationPrincipal Jwt jwt,
                                     @RequestParam(required = false) String q,
                                     @RequestParam(required = false) String provinceCode,
                                     @RequestParam(required = false) String regionCode,
                                     @RequestParam(required = false) Boolean active) {
        requireAdmin(jwt);
        return service.list(q, provinceCode, regionCode, active);
    }

    @GetMapping("/{code}")
    public PharmacyEntity find(@AuthenticationPrincipal Jwt jwt, @PathVariable String code) {
        requireAdmin(jwt);
        return service.find(code);
    }

    @PutMapping("/{code}")
    public PharmacyEntity update(@AuthenticationPrincipal Jwt jwt, @PathVariable String code,
                                 @Valid @RequestBody PharmacyDto request) {
        requireAdmin(jwt);
        return service.update(code, request);
    }

    @PutMapping("/{code}/deactivation")
    public PharmacyEntity deactivate(@AuthenticationPrincipal Jwt jwt, @PathVariable String code) {
        requireAdmin(jwt);
        return service.deactivate(code);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PharmacyEntity create(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody PharmacyDto request) {
        requireAdmin(jwt);
        return service.create(request);
    }

    private static void requireAdmin(Jwt jwt) {
        List<String> roles = jwt == null ? null : jwt.getClaimAsStringList("roles");
        if (roles == null || !roles.contains("ADMIN_PHARMACIE")) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Compte administrateur pharmacie requis.");
        }
    }
}
