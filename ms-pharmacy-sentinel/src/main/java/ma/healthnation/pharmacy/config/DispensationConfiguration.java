package ma.healthnation.pharmacy.config;

import java.net.http.HttpClient;
import java.time.Duration;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.util.matcher.AntPathRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.web.client.RestClient;

@Configuration
@EnableConfigurationProperties({DispensationSettings.class, TerritorySettings.class, PharmacyIntegrationSettings.class})
class DispensationConfiguration {

    @Bean
    @Order(1)
    SecurityFilterChain technicalIntegrationSecurity(HttpSecurity http) throws Exception {
        var technicalEndpoints = new OrRequestMatcher(
                new AntPathRequestMatcher(
                        "/api/v1/sentinel/pharmacy-integration-requests", HttpMethod.POST.name()),
                new AntPathRequestMatcher(
                        "/api/v1/sentinel/pharmacy-integration/shortage-alert-candidates", HttpMethod.GET.name()));

        return http.securityMatcher(technicalEndpoints)
                .csrf(AbstractHttpConfigurer::disable)
                .authorizeHttpRequests(auth -> auth.anyRequest().permitAll())
                .build();
    }

    @Bean
    @Order(2)
    SecurityFilterChain pharmacySecurity(HttpSecurity http) throws Exception {
        return http.csrf(AbstractHttpConfigurer::disable)
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.GET, "/actuator/health", "/actuator/health/**").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/sentinel/public/pharmacies",
                                "/api/v1/sentinel/public/medications", "/api/v1/sentinel/public/availability").permitAll()
                        .anyRequest().authenticated())
                .oauth2ResourceServer(server -> server
                        .jwt(jwt -> {}))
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
