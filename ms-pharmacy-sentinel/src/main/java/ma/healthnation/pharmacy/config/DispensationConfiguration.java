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
import org.springframework.security.oauth2.server.resource.web.DefaultBearerTokenResolver;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.util.matcher.AntPathRequestMatcher;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.client.RestClient;

@Configuration
@EnableConfigurationProperties({DispensationSettings.class, TerritorySettings.class, PharmacyIntegrationSettings.class})
class DispensationConfiguration {

    @Bean
    @Order(1)
    SecurityFilterChain technicalIntegrationSecurity(HttpSecurity http) throws Exception {
        return http
                .securityMatcher(technicalIntegrationMatcher())
                .csrf(AbstractHttpConfigurer::disable)
                .authorizeHttpRequests(auth -> auth.anyRequest().permitAll())
                .build();
    }

    @Bean
    @Order(2)
    SecurityFilterChain pharmacySecurity(HttpSecurity http) throws Exception {
        var jwtBearerTokenResolver = new DefaultBearerTokenResolver();
        return http.csrf(AbstractHttpConfigurer::disable)
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(DispensationConfiguration::isTechnicalIntegrationRequest).permitAll()
                        .requestMatchers(HttpMethod.GET, "/actuator/health", "/actuator/health/**").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/sentinel/public/pharmacies",
                                "/api/v1/sentinel/public/medications", "/api/v1/sentinel/public/availability").permitAll()
                        .anyRequest().authenticated())
                .oauth2ResourceServer(server -> server
                        .bearerTokenResolver(request -> isTechnicalIntegrationRequest(request)
                                ? null : jwtBearerTokenResolver.resolve(request))
                        .jwt(jwt -> {}))
                .build();
    }

    private static org.springframework.security.web.util.matcher.RequestMatcher technicalIntegrationMatcher() {
        var requests = new org.springframework.security.web.util.matcher.OrRequestMatcher(
                new AntPathRequestMatcher("/api/v1/sentinel/pharmacy-integration-requests", HttpMethod.POST.name()),
                new AntPathRequestMatcher("/api/v1/sentinel/pharmacy-integration-requests/", HttpMethod.POST.name()),
                new AntPathRequestMatcher("/api/v1/sentinel/pharmacy-integration/shortage-alert-candidates", HttpMethod.GET.name()),
                new AntPathRequestMatcher("/api/v1/sentinel/pharmacy-integration/shortage-alert-candidates/", HttpMethod.GET.name()));
        return requests;
    }

    private static boolean isTechnicalIntegrationRequest(HttpServletRequest request) {
        String path = request.getRequestURI();
        String contextPath = request.getContextPath();
        if (contextPath != null && !contextPath.isEmpty() && path.startsWith(contextPath)) {
            path = path.substring(contextPath.length());
        }
        return (HttpMethod.POST.matches(request.getMethod())
                    && ("/api/v1/sentinel/pharmacy-integration-requests".equals(path)
                        || "/api/v1/sentinel/pharmacy-integration-requests/".equals(path)))
                || (HttpMethod.GET.matches(request.getMethod())
                    && ("/api/v1/sentinel/pharmacy-integration/shortage-alert-candidates".equals(path)
                        || "/api/v1/sentinel/pharmacy-integration/shortage-alert-candidates/".equals(path)));
    }

    @Bean
    RestClient dispensationRestClient(RestClient.Builder builder) {
        var client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
        var factory = new JdkClientHttpRequestFactory(client);
        factory.setReadTimeout(Duration.ofSeconds(4));
        return builder.requestFactory(factory).build();
    }
}
