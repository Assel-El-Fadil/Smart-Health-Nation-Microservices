package com.g1.msfacturationamo.web;

import com.g1.msfacturationamo.service.PostFseConsultationService;
import com.g1.msfacturationamo.web.dto.ConsultationFseRequest;
import com.g1.msfacturationamo.web.dto.ConsultationFseResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ConsultationFseController {

    private final PostFseConsultationService service;

    public ConsultationFseController(PostFseConsultationService service) {
        this.service = service;
    }

    @PostMapping("/api/v1/fse/consultation")
    public ResponseEntity<ConsultationFseResponse> submitConsultation(
            @Valid @RequestBody ConsultationFseRequest request,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        ConsultationFseResponse response = service.submit(request, idempotencyKey);
        return ResponseEntity.status(response.replayed() ? HttpStatus.OK : HttpStatus.CREATED).body(response);
    }
}
