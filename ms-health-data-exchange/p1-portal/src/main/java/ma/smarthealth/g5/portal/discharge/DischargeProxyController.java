package ma.smarthealth.g5.portal.discharge;

import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.net.URI;
import java.time.Duration;
import java.nio.charset.StandardCharsets;
import java.util.List;
import ma.smarthealth.g5.portal.security.UserContextResolver;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.*;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

/** Same-origin access to the existing discharge API, with the verified user's JWT. */
@RestController
public class DischargeProxyController {
    private static final int MAX_BODY = 1024 * 1024;
    private final UserContextResolver users;
    private final RestClient client;
    private final String baseUrl;
    private final ObjectProvider<LocalDischargeToken> localTokens;

    public DischargeProxyController(UserContextResolver users, ObjectProvider<LocalDischargeToken> localTokens,
            @Value("${app.discharge.base-url:http://localhost:8014}") String configuredUrl) {
        this.users = users; this.localTokens=localTokens;
        URI uri = URI.create(configuredUrl);
        if (!List.of("http", "https").contains(uri.getScheme()) || uri.getHost() == null ||
                uri.getUserInfo() != null || uri.getQuery() != null || uri.getFragment() != null)
            throw new IllegalArgumentException("Invalid configured discharge URL");
        this.baseUrl = configuredUrl.replaceAll("/+$", "");
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(5));
        factory.setReadTimeout(Duration.ofSeconds(30));
        this.client = RestClient.builder().requestFactory(factory).build();
    }

    @RequestMapping(value = {"/api/v1/discharge", "/api/v1/discharge/**", "/api/reception", "/api/reception/**"},
            method = {RequestMethod.GET, RequestMethod.POST, RequestMethod.PUT})
    public ResponseEntity<byte[]> forward(HttpServletRequest request, @AuthenticationPrincipal Jwt jwt,
            @RequestHeader(name = "X-Active-Hospital-Id", required = false) String hospital) throws IOException {
        var user = users.resolve(jwt, hospital, true);
        String path = request.getRequestURI();
        boolean reception = path.equals("/api/reception") || path.startsWith("/api/reception/");
        if (!user.roles().contains(reception ? "RECEPTIONNISTE" : "MEDECIN"))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Role required");
        var local = localTokens.getIfAvailable();
        String token = local == null ? user.accessToken() : local.forUser(user, jwt);
        if (!(reception || path.equals("/api/v1/discharge") || path.startsWith("/api/v1/discharge/")) ||
                path.contains("..") || path.contains("%") || path.contains("\\"))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid discharge route");
        byte[] body = request.getInputStream().readNBytes(MAX_BODY + 1);
        if (body.length > MAX_BODY) throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "Request too large");
        URI target = URI.create(baseUrl + path + (request.getQueryString() == null ? "" : "?" + request.getQueryString()));
        try {
            var call = client.method(HttpMethod.valueOf(request.getMethod())).uri(target).headers(headers -> {
                headers.setBearerAuth(token);
                for (String name : List.of("Content-Type", "Accept")) {
                    String value = request.getHeader(name); if (value != null) headers.set(name, value);
                }
            });
            if (body.length > 0) call.body(body);
            return call.exchange((sent, response) -> {
                if (response.getStatusCode().value() == 401) {
                    String problem = "{\"detail\":\"Le service de sortie a refusé la session transmise. Vérifiez son profil actif et le secret local partagé.\"}";
                    return ResponseEntity.status(HttpStatus.BAD_GATEWAY).contentType(MediaType.APPLICATION_PROBLEM_JSON)
                            .body(problem.getBytes(StandardCharsets.UTF_8));
                }
                HttpHeaders headers = new HttpHeaders();
                if (response.getHeaders().containsHeader("Content-Type")) headers.put("Content-Type", response.getHeaders().get("Content-Type"));
                if (response.getHeaders().containsHeader("Content-Disposition")) headers.put("Content-Disposition", response.getHeaders().get("Content-Disposition"));
                headers.setCacheControl("no-store");
                return new ResponseEntity<>(response.getBody().readAllBytes(), headers, response.getStatusCode());
            });
        } catch (RestClientException e) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Discharge service unavailable", e);
        }
    }
}
