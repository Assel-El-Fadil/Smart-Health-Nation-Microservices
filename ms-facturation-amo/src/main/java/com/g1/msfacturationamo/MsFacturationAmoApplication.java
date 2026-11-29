package com.g1.msfacturationamo;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan("com.g1.msfacturationamo.config")
public class MsFacturationAmoApplication {

    public static void main(String[] args) {
        SpringApplication.run(MsFacturationAmoApplication.class, args);
    }
}
