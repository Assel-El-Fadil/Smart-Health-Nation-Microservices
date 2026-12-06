package ma.smarthealth.g5.portal;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class G5PortalApplication {
    public static void main(String[] args) {
        SpringApplication.run(G5PortalApplication.class, args);
    }
}
