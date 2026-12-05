package com.g1.msidentiteins;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
// Only the shared settings; dev-only properties are enabled by the dev-profile seeder itself.
/**
 * Entry point of ms-identite-ins: OAuth2 authorization server (tokens for the whole platform), user
 * accounts and roles, CIN + one-time-password login, and the INS identity services (LOT 2 matching,
 * LOT 3 patient card, consent and identity vigilance). Registers in Eureka as {@code MS-IDENTITE-INS}.
 */
@ConfigurationPropertiesScan("com.g1.msidentiteins.config")
public class MsIdentiteInsApplication {

    public static void main(String[] args) {
        SpringApplication.run(MsIdentiteInsApplication.class, args);
    }

}
