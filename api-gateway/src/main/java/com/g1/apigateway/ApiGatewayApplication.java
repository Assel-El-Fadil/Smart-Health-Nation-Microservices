package com.g1.apigateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * Entry point of the api-gateway: the platform's single public entry (reactive Spring Cloud Gateway).
 * Validates the JWTs issued by ms-identite-ins, routes {@code /api/v1/<service>/**} to services found in
 * Eureka, and applies CORS, rate limiting, circuit breakers and the uniform error format.
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class ApiGatewayApplication {

    public static void main(String[] args) {
        SpringApplication.run(ApiGatewayApplication.class, args);
    }

}
