package com.g1.msidentiteins.web;

import com.g1.msidentiteins.security.ActorAuthenticationToken;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * SMOKE-TEST ENDPOINT, temporary: exists only to prove end-to-end JWT validation
 * (client -> gateway -> identity service). Safe to delete once real endpoints exist.
 */
@RestController
@RequestMapping("/api/v1/ins")
class PingController {

    @GetMapping("/ping")
    Map<String, Object> ping(ActorAuthenticationToken authentication) {
        Jwt jwt = authentication.getToken();
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("status", "ok");
        body.put("subject", jwt.getSubject());
        body.put("audience", jwt.getAudience());
        return body;
    }
}
