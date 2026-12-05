package com.g1.msfacturationamo.web;

import com.g1.msfacturationamo.service.LiquidationService;
import com.g1.msfacturationamo.service.LiquidationService.LiquidationRequest;
import com.g1.msfacturationamo.service.LiquidationService.LiquidationResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class LiquidationController {

    private final LiquidationService liquidationService;

    public LiquidationController(LiquidationService liquidationService) {
        this.liquidationService = liquidationService;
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
