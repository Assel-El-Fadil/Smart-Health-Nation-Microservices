package com.g1.msidentiteins.web.compte;

import com.g1.msidentiteins.entity.Role;
import com.g1.msidentiteins.entity.StatutCompte;
import com.g1.msidentiteins.security.MethodSecurityConfig;
import com.g1.msidentiteins.security.ResourceServerConfig;
import com.g1.msidentiteins.service.compte.CompteSimpleService;
import com.g1.msidentiteins.service.compte.SuperAdminService;
import com.g1.msidentiteins.web.dto.compte.CompteResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.time.Instant;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Who may call what: SUPER_ADMIN users manage every account including super admins; the
 * back-office client scope manages ordinary accounts but never super admins; other roles nothing.
 */
@WebMvcTest(controllers = {SuperAdminController.class, ChercheurController.class})
@Import({ResourceServerConfig.class, MethodSecurityConfig.class})
class SuperAdminControllerWebTest {

    private static final String SUPER_ADMINS = "/api/v1/ins/comptes/super-admins";
    private static final String CHERCHEURS = "/api/v1/ins/comptes/chercheurs";
    private static final String ADMIN = """
            {"nom": "Admin", "prenom": "Deux", "email": "admin2@example.ma", "password": "motdepasse-solide"}
            """;
    private static final String COMPTE = """
            {"nom": "Haddad", "prenom": "Sara", "cin": "AB123456", "email": "sara@example.ma"}
            """;

    @Autowired
    private MockMvc mvc;

    @MockitoBean private JwtDecoder jwtDecoder;
    @MockitoBean private SuperAdminService superAdminService;
    @MockitoBean private CompteSimpleService compteSimpleService;

    private static RequestPostProcessor superAdmin() {
        return jwt().authorities(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN"));
    }

    private static RequestPostProcessor backoffice() {
        return jwt().authorities(new SimpleGrantedAuthority("SCOPE_" + MethodSecurityConfig.ACCOUNT_MANAGEMENT_SCOPE));
    }

    @Test
    void superAdminCreatesAnotherSuperAdmin() throws Exception {
        when(superAdminService.create(any())).thenReturn(response(2L, Role.SUPER_ADMIN));

        mvc.perform(post(SUPER_ADMINS).with(superAdmin()).contentType(MediaType.APPLICATION_JSON).content(ADMIN))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "http://localhost" + SUPER_ADMINS + "/2"))
                .andExpect(jsonPath("$.roles[0]").value("SUPER_ADMIN"));
    }

    @Test
    void backofficeScopeCannotTouchSuperAdmins() throws Exception {
        mvc.perform(post(SUPER_ADMINS).with(backoffice()).contentType(MediaType.APPLICATION_JSON).content(ADMIN))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        mvc.perform(get(SUPER_ADMINS).with(backoffice())).andExpect(status().isForbidden());
        mvc.perform(delete(SUPER_ADMINS + "/1").with(backoffice())).andExpect(status().isForbidden());
        verifyNoInteractions(superAdminService);
    }

    @Test
    void otherRolesAndAnonymousCallersAreRejected() throws Exception {
        mvc.perform(get(SUPER_ADMINS + "/1").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_AGENT_AGENCE"))))
                .andExpect(status().isForbidden());
        mvc.perform(get(SUPER_ADMINS + "/1"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        verifyNoInteractions(superAdminService);
    }

    @Test
    void superAdminAlsoManagesOrdinaryAccounts() throws Exception {
        when(compteSimpleService.create(eq(Role.CHERCHEUR), any())).thenReturn(response(5L, Role.CHERCHEUR));

        mvc.perform(post(CHERCHEURS).with(superAdmin()).contentType(MediaType.APPLICATION_JSON).content(COMPTE))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.roles[0]").value("CHERCHEUR"));
        verify(compteSimpleService).create(eq(Role.CHERCHEUR), any());
    }

    @Test
    void backofficeScopeStillManagesOrdinaryAccounts() throws Exception {
        when(compteSimpleService.create(eq(Role.CHERCHEUR), any())).thenReturn(response(6L, Role.CHERCHEUR));

        mvc.perform(post(CHERCHEURS).with(backoffice()).contentType(MediaType.APPLICATION_JSON).content(COMPTE))
                .andExpect(status().isCreated());
    }

    private static CompteResponse response(Long id, Role role) {
        Instant now = Instant.now();
        return new CompteResponse(id, "Admin", "Deux", null, "admin2@example.ma", null, java.util.List.of(role),
                StatutCompte.ACTIF, now, now, "test", "test");
    }
}
