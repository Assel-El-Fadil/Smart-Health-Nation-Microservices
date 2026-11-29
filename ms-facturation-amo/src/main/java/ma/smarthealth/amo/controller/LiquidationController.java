package ma.smarthealth.amo.controller;

import ma.smarthealth.amo.service.LiquidationService;
import ma.smarthealth.amo.service.LiquidationService.LiquidationRequest;
import ma.smarthealth.amo.service.LiquidationService.LiquidationResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
public class LiquidationController {

    private final LiquidationService liquidationService;

    public LiquidationController(LiquidationService liquidationService) {
        this.liquidationService = liquidationService;
    }

    @GetMapping("/health")
    public Map<String, Object> health() {
        return Map.of("status", "UP", "service", "ms-facturation-amo", "port", 8002);
    }

    @PostMapping("/api/v1/fse/liquidate")
    public LiquidationResponse liquidate(@RequestBody LiquidationRequest request) {
        return liquidationService.liquidate(request);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ProblemDetail requeteInvalide(IllegalArgumentException exception) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, exception.getMessage());
    }
}
