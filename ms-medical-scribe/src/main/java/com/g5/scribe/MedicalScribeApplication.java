package com.g5.scribe;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
@SpringBootApplication(exclude=org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration.class)
public class MedicalScribeApplication {
 public static void main(String[] args) { SpringApplication.run(MedicalScribeApplication.class,args); }
}