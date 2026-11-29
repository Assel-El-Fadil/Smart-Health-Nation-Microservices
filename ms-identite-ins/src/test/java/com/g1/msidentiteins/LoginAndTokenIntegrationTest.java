package com.g1.msidentiteins;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.g1.msidentiteins.support.TestDatabase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Real login and token issuance on MySQL, as a browser + frontend would do it:
 * back-office client (client_credentials, scope comptes.gestion) creates the accounts, then the
 * authorization-code flow with PKCE (authorize, login form with CSRF, code, token) issues a user
 * token whose claims are checked (roles, uid, email, etablissements, etablissement_actif).
 */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "eureka.client.enabled=false")
@ActiveProfiles("dev")
@EnabledIf(value = "com.g1.msidentiteins.support.TestDatabase#available", disabledReason = TestDatabase.DISABLED_REASON)
class LoginAndTokenIntegrationTest {

    private static final String REDIRECT_URI = "http://localhost:3000/callback";
    private static final String PASSWORD = "motdepasse-solide";
    private static final String RUN = Long.toString(System.currentTimeMillis(), 36);
    private static final Pattern CSRF = Pattern.compile("name=\"_csrf\" type=\"hidden\" value=\"([^\"]+)\"");

    private final HttpClient http = HttpClient.newHttpClient();

    @LocalServerPort
    private int port;

    @Autowired
    private ObjectMapper objectMapper;

    private String backofficeToken;

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        TestDatabase.register(registry);
    }

    @BeforeEach
    void backofficeClient() throws Exception {
        HttpResponse<String> response = tokenRequest("platform-backoffice", "backoffice-secret",
                "grant_type=client_credentials&scope=comptes.gestion");
        assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
        backofficeToken = objectMapper.readTree(response.body()).path("access_token").asText();
    }

    @Test
    void backofficeTokenCarriesTheManagementScopeAndNoUserClaims() throws Exception {
        JsonNode claims = claims(backofficeToken);
        assertThat(claims.path("scope").toString()).contains("comptes.gestion");
        assertThat(claims.has("uid")).isFalse();
        assertThat(claims.has("roles")).isFalse();
        // and it may call the account API
        assertThat(api("GET", "/api/v1/ins/comptes/medecins", null).statusCode()).isEqualTo(200);
    }

    @Test
    void doctorLogsInAndGetsAccountRolesAndEtablissementClaims() throws Exception {
        String email = "dr.login." + RUN + "@example.ma";
        long id = createDoctor(email, "CHU_A_" + RUN, "CHU_B_" + RUN);

        PkceCode code = authorize(email, PASSWORD, "CHU_B_" + RUN);
        assertThat(code).as("login should succeed").isNotNull();
        HttpResponse<String> token = exchange(code);
        assertThat(token.statusCode()).as(token.body()).isEqualTo(200);

        JsonNode claims = claims(objectMapper.readTree(token.body()).path("access_token").asText());
        assertThat(claims.path("roles").get(0).asText()).isEqualTo("MEDECIN");
        assertThat(claims.path("uid").asText()).isEqualTo(String.valueOf(id));
        assertThat(claims.path("email").asText()).isEqualTo(email);
        assertThat(claims.path("etablissements").toString()).contains("CHU_A_" + RUN, "CHU_B_" + RUN);
        assertThat(claims.path("etablissement_actif").asText()).isEqualTo("CHU_B_" + RUN);
        assertThat(claims.path("aud").toString()).contains("platform-api");
    }

    @Test
    void requestingAnUnauthorisedEtablissementIsRefusedAtTokenIssuance() throws Exception {
        String email = "dr.etab." + RUN + "@example.ma";
        createDoctor(email, "CHU_C_" + RUN);

        PkceCode code = authorize(email, PASSWORD, "CHU_OTHER");
        HttpResponse<String> token = exchange(code);

        assertThat(token.statusCode()).isEqualTo(400);
        assertThat(objectMapper.readTree(token.body()).path("error").asText()).isEqualTo("invalid_request");
    }

    @Test
    void wrongPasswordAndDeactivatedAccountCannotLogIn() throws Exception {
        String email = "dr.off." + RUN + "@example.ma";
        long id = createDoctor(email, "CHU_D_" + RUN);

        assertThat(authorize(email, "not-the-password", null)).isNull();

        assertThat(api("DELETE", "/api/v1/ins/comptes/medecins/" + id, null).statusCode()).isEqualTo(204);
        assertThat(authorize(email, PASSWORD, null)).isNull();
    }

    // ------------------------------------------------------------------ helpers: accounts

    private long createDoctor(String email, String... etablissements) throws Exception {
        StringBuilder affectations = new StringBuilder();
        for (String etablissement : etablissements) {
            if (!affectations.isEmpty()) {
                affectations.append(',');
            }
            affectations.append("{\"etablissement_id\": \"").append(etablissement)
                    .append("\", \"service_affectation\": \"Cardiologie\"}");
        }
        HttpResponse<String> created = api("POST", "/api/v1/ins/comptes/medecins", """
                {"compte": {"nom": "Login", "prenom": "Test", "email": "%s", "password": "%s"},
                 "specialite": "Cardiologie", "affectations": [%s]}
                """.formatted(email, PASSWORD, affectations));
        assertThat(created.statusCode()).as(created.body()).isEqualTo(201);
        return objectMapper.readTree(created.body()).path("compte").path("id").asLong();
    }

    private HttpResponse<String> api(String method, String path, String json) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(url(path)))
                .header("Authorization", "Bearer " + backofficeToken)
                .header("Accept", "application/json");
        if (json != null) {
            builder.header("Content-Type", "application/json").method(method, HttpRequest.BodyPublishers.ofString(json));
        } else {
            builder.method(method, HttpRequest.BodyPublishers.noBody());
        }
        return http.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }

    // ------------------------------------------------------------------ helpers: OAuth2 authorization-code + PKCE

    record PkceCode(String code, String verifier) {
    }

    /** Browser part of the flow; returns the authorization code, or null if the login is refused. */
    private PkceCode authorize(String email, String password, String etablissement) throws Exception {
        HttpClient browser = HttpClient.newBuilder()
                .cookieHandler(new CookieManager(null, CookiePolicy.ACCEPT_ALL))
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
        String verifier = randomVerifier();
        String authorize = url("/oauth2/authorize?response_type=code&client_id=platform-dev-client&scope=openid"
                + "&redirect_uri=" + enc(REDIRECT_URI) + "&state=st-" + RUN
                + "&code_challenge=" + challenge(verifier) + "&code_challenge_method=S256"
                + (etablissement != null ? "&etablissement_id=" + enc(etablissement) : ""));

        HttpResponse<String> toLogin = browser.send(htmlGet(authorize), HttpResponse.BodyHandlers.ofString());
        assertThat(toLogin.statusCode()).isEqualTo(302);
        assertThat(location(toLogin)).endsWith("/login");

        HttpResponse<String> loginPage = browser.send(htmlGet(url("/login")), HttpResponse.BodyHandlers.ofString());
        Matcher csrf = CSRF.matcher(loginPage.body());
        assertThat(csrf.find()).as("CSRF token on the login page").isTrue();

        HttpResponse<String> loggedIn = browser.send(HttpRequest.newBuilder(URI.create(url("/login")))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString("username=" + enc(email) + "&password=" + enc(password)
                        + "&_csrf=" + enc(csrf.group(1))))
                .build(), HttpResponse.BodyHandlers.ofString());
        assertThat(loggedIn.statusCode()).isEqualTo(302);
        if (location(loggedIn).contains("error")) {
            return null;
        }

        HttpResponse<String> toClient = browser.send(htmlGet(URI.create(url("/")).resolve(location(loggedIn)).toString()),
                HttpResponse.BodyHandlers.ofString());
        assertThat(toClient.statusCode()).as(toClient.body()).isEqualTo(302);
        String callback = location(toClient);
        assertThat(callback).startsWith(REDIRECT_URI).contains("state=st-" + RUN);
        Matcher code = Pattern.compile("[?&]code=([^&]+)").matcher(callback);
        assertThat(code.find()).isTrue();
        return new PkceCode(code.group(1), verifier);
    }

    private HttpResponse<String> exchange(PkceCode code) throws Exception {
        return tokenRequest("platform-dev-client", "dev-secret", "grant_type=authorization_code&code=" + code.code()
                + "&redirect_uri=" + enc(REDIRECT_URI) + "&code_verifier=" + code.verifier());
    }

    private HttpResponse<String> tokenRequest(String clientId, String secret, String form) throws Exception {
        String basic = Base64.getEncoder().encodeToString((clientId + ":" + secret).getBytes(StandardCharsets.UTF_8));
        return http.send(HttpRequest.newBuilder(URI.create(url("/oauth2/token")))
                .header("Authorization", "Basic " + basic)
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(form))
                .build(), HttpResponse.BodyHandlers.ofString());
    }

    private JsonNode claims(String jwt) throws Exception {
        return objectMapper.readTree(Base64.getUrlDecoder().decode(jwt.split("\\.")[1]));
    }

    private static HttpRequest htmlGet(String url) {
        return HttpRequest.newBuilder(URI.create(url)).header("Accept", "text/html").GET().build();
    }

    private static String location(HttpResponse<?> response) {
        return response.headers().firstValue("Location").orElse("");
    }

    private static String randomVerifier() {
        byte[] bytes = new byte[32];
        new SecureRandom().nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static String challenge(String verifier) throws Exception {
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(verifier.getBytes(StandardCharsets.US_ASCII));
        return Base64.getUrlEncoder().withoutPadding().encodeToString(digest);
    }

    private static String enc(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private String url(String path) {
        return "http://localhost:" + port + path;
    }
}
