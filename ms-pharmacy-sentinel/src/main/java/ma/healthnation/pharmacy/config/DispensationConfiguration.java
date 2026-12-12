package ma.healthnation.pharmacy.config;

import java.net.http.HttpClient;
import java.time.Duration;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.core.Authentication;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.oauth2.server.resource.web.DefaultBearerTokenResolver;
import org.springframework.security.web.SecurityFilterChain;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.client.RestClient;

@Configuration
@EnableConfigurationProperties({DispensationSettings.class, TerritorySettings.class, PharmacyIntegrationSettings.class})
class DispensationConfiguration {

    @Bean
    SecurityFilterChain pharmacySecurity(HttpSecurity http) throws Exception {
        var jwtBearerTokenResolver = new DefaultBearerTokenResolver();
        return http.csrf(AbstractHttpConfigurer::disable)
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.GET, "/actuator/health", "/actuator/health/**").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/sentinel/public/pharmacies",
                                "/api/v1/sentinel/public/medications", "/api/v1/sentinel/public/availability").permitAll()
                        .requestMatchers("/error").permitAll()
                        .anyRequest().access((authentication, context) -> authorizeRequest(
                                authentication.get(), context.getRequest())))
                .oauth2ResourceServer(server -> server
                        .bearerTokenResolver(request -> isTechnicalIntegrationRequest(request)
                                ? null : jwtBearerTokenResolver.resolve(request))
                        .jwt(jwt -> {}))
                .build();
    }

    private static AuthorizationDecision authorizeRequest(Authentication authentication,
                                                          HttpServletRequest request) {
        boolean technical = isTechnicalIntegrationRequest(request);
        System.err.printf("SECURITY_CHECK method=%s uri=%s context=%s technical=%s%n",
                request.getMethod(), request.getRequestURI(), request.getContextPath(), technical);
        if (technical) {
            return new AuthorizationDecision(true);
        }
        boolean authenticated = authentication != null
                && authentication.isAuthenticated()
                && !(authentication instanceof AnonymousAuthenticationToken);
        return new AuthorizationDecision(authenticated);
    }

    private static boolean isTechnicalIntegrationRequest(HttpServletRequest request) {
        String path = request.getRequestURI();
        String contextPath = request.getContextPath();
        if (contextPath != null && !contextPath.isEmpty() && path.startsWith(contextPath)) {
            path = path.substring(contextPath.length());
        }
        return (HttpMethod.POST.matches(request.getMethod())
                    && path.contains("/api/v1/sentinel/pharmacy-integration-requests"))
                || (HttpMethod.GET.matches(request.getMethod())
                    && path.contains("/api/v1/sentinel/pharmacy-integration/shortage-alert-candidates"));
    }

    @Bean
    RestClient dispensationRestClient(RestClient.Builder builder) {
        var client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
        var factory = new JdkClientHttpRequestFactory(client);
        factory.setReadTimeout(Duration.ofSeconds(4));
        return builder.requestFactory(factory).build();
    }
}
