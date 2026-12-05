package ma.healthnation.pharmacy.dispensation;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Optional;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.client.RestClient;

@Configuration
@EnableConfigurationProperties(DispensationSettings.class)
class DispensationConfiguration {

    @Bean
    SecurityFilterChain pharmacySecurity(HttpSecurity http) throws Exception {
        return http.csrf(AbstractHttpConfigurer::disable)
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.GET, "/actuator/health", "/actuator/health/**").permitAll()
                        .anyRequest().authenticated())
                .oauth2ResourceServer(server -> server.jwt(jwt -> {}))
                .build();
    }

    @Bean
    RestClient dispensationRestClient(RestClient.Builder builder) {
        var client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
        var factory = new JdkClientHttpRequestFactory(client);
        factory.setReadTimeout(Duration.ofSeconds(4));
        return builder.requestFactory(factory).build();
    }
}

@ConfigurationProperties("pharmacy.dispensation")
record DispensationSettings(String identityUrl, String dpiUrl, String billingUrl,
                            java.util.Map<String, String> offices, java.util.Map<String, java.math.BigDecimal> prices, java.util.Map<String, String> productCodes) {
    Optional<String> office(String uid) {
        return Optional.ofNullable(offices).map(mapping -> mapping.get(uid));
    }

    String productCode(String label) {
        return productCodes == null ? null : productCodes.get(label);
    }

    java.math.BigDecimal price(String medicationCode) {
        return prices == null ? null : prices.get(medicationCode);
    }
}
