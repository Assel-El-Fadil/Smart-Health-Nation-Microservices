package ma.smarthealth.g5.discharge.config;

import ma.smarthealth.g5.discharge.security.LocalIdentityFilter;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import java.util.List;
import java.nio.charset.StandardCharsets;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtValidationException;
import org.slf4j.LoggerFactory;

@Configuration(proxyBeanMethods = false)
public class SecurityConfiguration {
    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, ObjectProvider<LocalIdentityFilter> localFilter) throws Exception {
        http.csrf(AbstractHttpConfigurer::disable).cors(Customizer.withDefaults())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/", "/index.html", "/styles.css", "/app.js", "/actuator/health", "/actuator/health/**", "/actuator/info", "/actuator/prometheus", "/docs", "/swagger-ui/**", "/v3/api-docs/**").permitAll()
                        .anyRequest().authenticated())
                .oauth2ResourceServer(oauth -> oauth.jwt(jwt -> {}));
        LocalIdentityFilter local = localFilter.getIfAvailable();
        if (local != null) http.addFilterBefore(local, BearerTokenAuthenticationFilter.class);
        return http.build();
    }

    @Bean @Profile("local & !mysql & !prod & !production")
    LocalIdentityFilter localIdentityFilter() { return new LocalIdentityFilter(); }

    @Bean @Profile("local & !mysql & !prod & !production")
    JwtDecoder localJwtDecoder(@Value("${APP_AUTH_MOCK_SECRET:local-only-demo-secret-change-before-deployment}") String secret) {
        byte[] key=secret.getBytes(StandardCharsets.UTF_8);
        if (key.length<32) throw new IllegalStateException("Local JWT secret must contain at least 32 bytes");
        var decoder=NimbusJwtDecoder.withSecretKey(new SecretKeySpec(key,"HmacSHA256")).macAlgorithm(MacAlgorithm.HS256).build();
        decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer("g5-local-mock"));
        return token -> {
            try {
                return decoder.decode(token);
            } catch (JwtValidationException e) {
                LoggerFactory.getLogger(SecurityConfiguration.class).warn(
                        "Jeton local refusé : expiration, date de validité ou émetteur incorrect.");
                throw e;
            } catch (JwtException e) {
                LoggerFactory.getLogger(SecurityConfiguration.class).warn(
                        "Jeton local refusé : signature ou format invalide ; vérifier le secret partagé entre les services.");
                throw e;
            }
        };
    }

    @Bean @Profile("local & !mysql & !prod & !production")
    FilterRegistrationBean<LocalIdentityFilter> disableServletRegistration(LocalIdentityFilter filter) {
        FilterRegistrationBean<LocalIdentityFilter> registration = new FilterRegistrationBean<>(filter);
        registration.setEnabled(false);
        return registration;
    }

    @Bean(name = "corsConfigurationSource") @Profile("local & !mysql & !prod & !production")
    CorsConfigurationSource localCors() {
        CorsConfiguration cors = new CorsConfiguration();
        cors.setAllowedOrigins(List.of("http://localhost:8013", "http://127.0.0.1:8013", "http://localhost:4173", "http://127.0.0.1:4173"));
        cors.setAllowedMethods(List.of("GET", "POST", "PUT", "OPTIONS"));
        cors.setAllowedHeaders(List.of("Content-Type", "X-Local-Role", "X-Active-Hospital"));
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", cors);
        return source;
    }
}
