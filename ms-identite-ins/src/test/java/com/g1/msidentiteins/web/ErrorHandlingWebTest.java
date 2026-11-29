package com.g1.msidentiteins.web;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.g1.msidentiteins.entity.UniteAgence;
import com.g1.msidentiteins.security.MethodSecurityConfig;
import com.g1.msidentiteins.security.ResourceServerConfig;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Every kind of error comes back in the same {@code ErrorResponse} shape, with the right status and code. */
@WebMvcTest(controllers = ErrorHandlingWebTest.ErrorTestController.class)
@Import({ResourceServerConfig.class, MethodSecurityConfig.class, ErrorHandlingWebTest.ErrorTestController.class})
class ErrorHandlingWebTest {

    private static final String BASE = "/api/test-errors";

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    @RestController
    @RequestMapping(BASE)
    static class ErrorTestController {

        record Body(@NotBlank @JsonProperty("matricule_agence") String matriculeAgence,
                    @NotNull @JsonProperty("unite_affectation") UniteAgence uniteAffectation) {
        }

        @GetMapping("/bad-request")
        void badRequest() {
            throw new BadRequestException("SERVICE_AFFECTATION_INVALIDE", "Valeur invalide.");
        }

        @GetMapping("/forbidden")
        void forbidden() {
            throw new ForbiddenException("FORBIDDEN", "Opération interdite.");
        }

        @GetMapping("/not-found")
        void notFound() {
            throw new NotFoundException("COMPTE_INTROUVABLE", "Compte introuvable : 9");
        }

        @GetMapping("/conflict")
        void conflict() {
            throw new ConflictException("EMAIL_DEJA_UTILISE", "Cette adresse e-mail est déjà utilisée.");
        }

        @GetMapping("/rule")
        void rule() {
            throw new BusinessRuleException("AFFECTATION_NON_AUTORISEE", "Interdit pour ce rôle.");
        }

        @GetMapping("/boom")
        void boom() {
            throw new IllegalStateException("jdbc:mysql://db password=secret");
        }

        @GetMapping("/admin-only")
        @PreAuthorize("hasAuthority('SCOPE_admin')")
        String adminOnly() {
            return "ok";
        }

        @PostMapping("/body")
        String body(@Valid @RequestBody Body body) {
            return "ok";
        }
    }

    // ------------------------------------------------------------------ shape

    @Test
    void everyErrorHasTheSameKeysAndTheCorrelationIdOfTheResponse() throws Exception {
        MvcResult result = expectError(mvc.perform(get(BASE + "/conflict").with(jwt())), 409, "EMAIL_DEJA_UTILISE")
                .andExpect(jsonPath("$.error").value("Conflict"))
                .andExpect(jsonPath("$.message").value("Cette adresse e-mail est déjà utilisée."))
                .andExpect(jsonPath("$.path").value(BASE + "/conflict"))
                .andExpect(jsonPath("$.details").isEmpty())
                .andReturn();
        String header = result.getResponse().getHeader("X-Correlation-ID");
        assertThat(result.getResponse().getContentAsString()).contains("\"correlation_id\":\"" + header + "\"");
    }

    @Test
    void callerCorrelationIdIsKeptWhenPlainAndReplacedOtherwise() throws Exception {
        mvc.perform(get(BASE + "/not-found").with(jwt()).header("X-Correlation-ID", "front-123"))
                .andExpect(jsonPath("$.correlation_id").value("front-123"));
        mvc.perform(get(BASE + "/not-found").with(jwt()).header("X-Correlation-ID", "<script>"))
                .andExpect(jsonPath("$.correlation_id").value(org.hamcrest.Matchers.not("<script>")));
    }

    // ------------------------------------------------------------------ typed business exceptions

    @Test
    void typedExceptionsMapToTheirStatus() throws Exception {
        expectError(mvc.perform(get(BASE + "/bad-request").with(jwt())), 400, "SERVICE_AFFECTATION_INVALIDE");
        expectError(mvc.perform(get(BASE + "/forbidden").with(jwt())), 403, "FORBIDDEN");
        expectError(mvc.perform(get(BASE + "/not-found").with(jwt())), 404, "COMPTE_INTROUVABLE");
        expectError(mvc.perform(get(BASE + "/conflict").with(jwt())), 409, "EMAIL_DEJA_UTILISE");
        expectError(mvc.perform(get(BASE + "/rule").with(jwt())), 422, "AFFECTATION_NON_AUTORISEE")
                .andExpect(jsonPath("$.error").value("Unprocessable Entity"));
    }

    // ------------------------------------------------------------------ security

    @Test
    void missingTokenIsAUniform401FromTheSecurityFilter() throws Exception {
        expectError(mvc.perform(get(BASE + "/conflict")), 401, "UNAUTHENTICATED")
                .andExpect(header().string("WWW-Authenticate", containsString("Bearer")))
                .andExpect(jsonPath("$.path").value(BASE + "/conflict"));
    }

    @Test
    void methodSecurityDenialIsAUniform403() throws Exception {
        expectError(mvc.perform(get(BASE + "/admin-only").with(jwt())), 403, "FORBIDDEN");
    }

    // ------------------------------------------------------------------ request problems

    @Test
    void validationErrorsListTheFieldsWithTheirJsonNames() throws Exception {
        expectError(mvc.perform(post(BASE + "/body").with(jwt()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"matricule_agence\": \" \", \"unite_affectation\": null}")), 400, "VALIDATION_ERROR")
                .andExpect(jsonPath("$.details[*].field").value(hasItem("matricule_agence")))
                .andExpect(jsonPath("$.details[*].field").value(hasItem("unite_affectation")));
    }

    @Test
    void invalidEnumValueNamesTheFieldAndTheAllowedValues() throws Exception {
        expectError(mvc.perform(post(BASE + "/body").with(jwt()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"matricule_agence\": \"M1\", \"unite_affectation\": \"INCONNUE\"}")), 400, "MALFORMED_REQUEST")
                .andExpect(jsonPath("$.details[0].field").value("unite_affectation"))
                .andExpect(jsonPath("$.details[0].message").value(containsString("AI_GRC")));
    }

    @Test
    void malformedJsonIs400() throws Exception {
        expectError(mvc.perform(post(BASE + "/body").with(jwt()).contentType(MediaType.APPLICATION_JSON)
                .content("{not json")), 400, "MALFORMED_REQUEST");
    }

    @Test
    void unknownPathIs404() throws Exception {
        expectError(mvc.perform(get("/api/does-not-exist").with(jwt())), 404, "RESOURCE_NOT_FOUND");
    }

    @Test
    void wrongMethodIs405() throws Exception {
        expectError(mvc.perform(delete(BASE + "/body").with(jwt())), 405, "METHOD_NOT_ALLOWED")
                .andExpect(header().string("Allow", notNullValue()));
    }

    @Test
    void wrongContentTypeIs415() throws Exception {
        expectError(mvc.perform(post(BASE + "/body").with(jwt()).contentType(MediaType.TEXT_PLAIN).content("x")),
                415, "UNSUPPORTED_MEDIA_TYPE");
    }

    // ------------------------------------------------------------------ unexpected

    @Test
    void unexpectedErrorsAreA500WithoutInternalDetails() throws Exception {
        MvcResult result = expectError(mvc.perform(get(BASE + "/boom").with(jwt())), 500, "INTERNAL_ERROR").andReturn();
        assertThat(result.getResponse().getContentAsString())
                .doesNotContain("secret").doesNotContain("jdbc").doesNotContain("IllegalStateException");
    }

    // ------------------------------------------------------------------ helpers

    private static ResultActions expectError(ResultActions actions, int status, String code) throws Exception {
        return actions
                .andExpect(status().is(status))
                .andExpect(jsonPath("$.status").value(status))
                .andExpect(jsonPath("$.code").value(code))
                .andExpect(jsonPath("$.error").isString())
                .andExpect(jsonPath("$.message").isString())
                .andExpect(jsonPath("$.path").isString())
                .andExpect(jsonPath("$.timestamp").isString())
                .andExpect(jsonPath("$.correlation_id").isString())
                .andExpect(jsonPath("$.details").isArray());
    }
}
