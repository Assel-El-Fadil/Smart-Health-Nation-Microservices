package ma.healthnation.pharmacy.controller;

import java.net.URI;
import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import ma.healthnation.pharmacy.dto.ShortageReportRequest;
import ma.healthnation.pharmacy.dto.ShortageReportResponse;
import ma.healthnation.pharmacy.entity.ShortageStatus;
import ma.healthnation.pharmacy.service.ShortageReportService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/v1/sentinel/shortages")
public class ShortageReportController {
    private final ShortageReportService service;

    public ShortageReportController(ShortageReportService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<ShortageReportResponse> report(
            @AuthenticationPrincipal Jwt jwt,
            @RequestHeader(name = PharmacyActorContextResolver.OFFICE_HEADER, required = false) String office,
            @Valid @RequestBody ShortageReportRequest request) {
        ShortageReportResponse response = service.report(jwt, office, request);
        return ResponseEntity.created(URI.create("/api/v1/sentinel/shortages/" + response.id())).body(response);
    }

    @GetMapping
    public List<ShortageReportResponse> list(
            @AuthenticationPrincipal Jwt jwt,
            @RequestHeader(name = PharmacyActorContextResolver.OFFICE_HEADER, required = false) String office,
            @RequestParam(required = false) ShortageStatus status,
            @RequestParam(defaultValue = "50") @Min(1) @Max(100) int limit) {
        return service.list(jwt, office, status, limit);
    }

    @GetMapping("/{id}")
    public ShortageReportResponse get(@AuthenticationPrincipal Jwt jwt,
            @RequestHeader(name = PharmacyActorContextResolver.OFFICE_HEADER, required = false) String office, @PathVariable UUID id) {
        return service.get(jwt, office, id);
    }

    @PostMapping("/{id}/resolve")
    public ShortageReportResponse resolve(@AuthenticationPrincipal Jwt jwt,
            @RequestHeader(name = PharmacyActorContextResolver.OFFICE_HEADER, required = false) String office, @PathVariable UUID id) {
        return service.resolve(jwt, office, id);
    }
}
