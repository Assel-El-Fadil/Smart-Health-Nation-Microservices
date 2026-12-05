package ma.healthnation.pharmacy.shortage.controller;

import java.net.URI;
import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import ma.healthnation.pharmacy.shortage.dto.ShortageReportRequest;
import ma.healthnation.pharmacy.shortage.dto.ShortageReportResponse;
import ma.healthnation.pharmacy.shortage.entity.ShortageStatus;
import ma.healthnation.pharmacy.shortage.service.ShortageReportService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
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
            @Valid @RequestBody ShortageReportRequest request) {
        ShortageReportResponse response = service.report(jwt, request);
        return ResponseEntity.created(URI.create("/api/v1/sentinel/shortages/" + response.id())).body(response);
    }

    @GetMapping
    public List<ShortageReportResponse> list(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) ShortageStatus status,
            @RequestParam(defaultValue = "50") @Min(1) @Max(100) int limit) {
        return service.list(jwt, status, limit);
    }

    @GetMapping("/{id}")
    public ShortageReportResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return service.get(jwt, id);
    }

    @PostMapping("/{id}/resolve")
    public ShortageReportResponse resolve(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return service.resolve(jwt, id);
    }
}
