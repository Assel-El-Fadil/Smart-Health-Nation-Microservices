package com.g1.msidentiteins;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
// Only the shared settings; dev-only properties are enabled by the dev-profile seeder itself.
@ConfigurationPropertiesScan("com.g1.msidentiteins.config")
public class MsIdentiteInsApplication {

    public static void main(String[] args) {
        SpringApplication.run(MsIdentiteInsApplication.class, args);
    }

}
