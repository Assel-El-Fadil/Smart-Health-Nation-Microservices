package com.g1.msidentiteins.web.compte;

import com.g1.msidentiteins.entity.Role;
import com.g1.msidentiteins.entity.StatutAffectation;
import com.g1.msidentiteins.entity.StatutCompte;
import com.g1.msidentiteins.security.MethodSecurityConfig;
import com.g1.msidentiteins.security.ResourceServerConfig;
import com.g1.msidentiteins.service.compte.AffectationEtablissementService;
import com.g1.msidentiteins.service.compte.AgentAgenceService;
import com.g1.msidentiteins.service.compte.AnalysteCertService;
import com.g1.msidentiteins.service.compte.CompteSimpleService;
import com.g1.msidentiteins.service.compte.ComptePatientService;
import com.g1.msidentiteins.service.compte.DeclarantHopitalService;
import com.g1.msidentiteins.service.compte.MedecinService;
import com.g1.msidentiteins.service.compte.MembreComiteCertificationService;
import com.g1.msidentiteins.service.compte.PharmacienService;
import com.g1.msidentiteins.service.compte.ReceptionnisteService;
import com.g1.msidentiteins.web.dto.compte.AffectationResponse;
import com.g1.msidentiteins.web.dto.compte.CompteCreateRequest;
import com.g1.msidentiteins.web.dto.compte.ComptePatientCreateRequest;
import com.g1.msidentiteins.web.dto.compte.ComptePatientResponse;
import com.g1.msidentiteins.web.dto.compte.CompteResponse;
import com.g1.msidentiteins.web.dto.compte.MedecinCreateRequest;
import com.g1.msidentiteins.web.dto.compte.MedecinResponse;
import com.g1.msidentiteins.web.dto.compte.PharmacienResponse;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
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
 * Controllers behind the real {@code /api/**} security chain (ResourceServerConfig) and method
 * security, with mocked services: paths, auth, validation error format, role injection.
 */
@WebMvcTest(controllers = {
        AgentAgenceController.class, MembreComiteCertificationController.class, AnalysteCertController.class,
        MedecinController.class, DeclarantHopitalController.class, ReceptionnisteController.class,
        ChercheurController.class, MembreComiteRechercheController.class, PharmacienController.class,
        AdminPharmacieController.class, AnalysteFraudeController.class, AgentAmoController.class,
        ComptePatientController.class})
@Import({ResourceServerConfig.class, MethodSecurityConfig.class})
class ComptesControllersWebTest {

    private static final String MEDECINS = "/api/v1/ins/comptes/medecins";
    private static final String CHERCHEURS = "/api/v1/ins/comptes/chercheurs";
    private static final String PATIENTS = "/api/v1/ins/comptes/patients";

    @Autowired
    private MockMvc mvc;

    @MockitoBean private JwtDecoder jwtDecoder;
    @MockitoBean private AgentAgenceService agentAgenceService;
    @MockitoBean private MembreComiteCertificationService membreComiteCertificationService;
    @MockitoBean private AnalysteCertService analysteCertService;
    @MockitoBean private MedecinService medecinService;
    @MockitoBean private DeclarantHopitalService declarantHopitalService;
    @MockitoBean private ReceptionnisteService receptionnisteService;
    @MockitoBean private CompteSimpleService compteSimpleService;
    @MockitoBean private PharmacienService pharmacienService;
    @MockitoBean private AffectationEtablissementService affectationService;
    @MockitoBean private ComptePatientService comptePatientService;

    private static RequestPostProcessor manager() {
        return jwt().authorities(new SimpleGrantedAuthority("SCOPE_" + MethodSecurityConfig.ACCOUNT_MANAGEMENT_SCOPE));
    }

    // ------------------------------------------------------------------ authentication / authorization

    @Test
    void noTokenIsRejectedWith401JsonError() throws Exception {
        mvc.perform(get(MEDECINS + "/1"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        verifyNoInteractions(medecinService);
    }

    @Test
    void tokenWithoutTheManagementScopeIsRejectedWith403() throws Exception {
        mvc.perform(get(MEDECINS + "/1").with(jwt()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        mvc.perform(post(CHERCHEURS).with(jwt().authorities(new SimpleGrantedAuthority("ROLE_MEDECIN")))
                        .contentType(MediaType.APPLICATION_JSON).content(compteJson("role-only@example.ma")))
                .andExpect(status().isForbidden());
        verifyNoInteractions(medecinService, compteSimpleService);
    }

    @Test
    void receptionistAndManagersCanCreatePatientAccountsButNotOtherAccounts() throws Exception {
        when(comptePatientService.create(any())).thenReturn(
                new ComptePatientResponse(compteResponse(3L, Role.PATIENT), "INS-MA-0003"));
        String body = """
                {"ins": "INS-MA-0003", "email": "p@example.ma"}
                """;
        RequestPostProcessor receptionist = jwt().authorities(new SimpleGrantedAuthority("ROLE_RECEPTIONNISTE"));

        mvc.perform(post(PATIENTS).with(receptionist).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", org.hamcrest.Matchers.endsWith(PATIENTS + "/3")))
                .andExpect(jsonPath("$.ins").value("INS-MA-0003"))
                .andExpect(jsonPath("$.compte.roles[0]").value("PATIENT"));
        mvc.perform(post(PATIENTS).with(manager()).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated());
        ArgumentCaptor<ComptePatientCreateRequest> sent = ArgumentCaptor.forClass(ComptePatientCreateRequest.class);
        verify(comptePatientService, org.mockito.Mockito.times(2)).create(sent.capture());
        assertThat(sent.getValue().ins()).isEqualTo("INS-MA-0003");

        // a receptionist manages patient accounts only
        mvc.perform(get(MEDECINS + "/1").with(receptionist)).andExpect(status().isForbidden());
        verifyNoInteractions(medecinService);
    }

    @Test
    void doctorsAndPatientsCannotManagePatientAccounts() throws Exception {
        for (String role : List.of("ROLE_MEDECIN", "ROLE_PATIENT")) {
            mvc.perform(get(PATIENTS).with(jwt().authorities(new SimpleGrantedAuthority(role))))
                    .andExpect(status().isForbidden());
        }
        mvc.perform(post(PATIENTS).with(manager()).contentType(MediaType.APPLICATION_JSON).content("{\"email\": \"p@example.ma\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details[0].field").value("ins"));
        verifyNoInteractions(comptePatientService);
    }

    // ------------------------------------------------------------------ validation / error format

    @Test
    void validationErrorsUseTheServiceErrorFormat() throws Exception {
        String invalid = """
                {"compte": {"nom": "", "prenom": "Y", "cin": "123", "email": "not-an-email"},
                 "specialite": "Cardiologie"}
                """;
        mvc.perform(post(MEDECINS).with(manager()).contentType(MediaType.APPLICATION_JSON).content(invalid))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.details[*].field").value(org.hamcrest.Matchers.hasItems(
                        "compte.nom", "compte.cin", "compte.email")));
        verifyNoInteractions(medecinService);
    }

    @Test
    void invalidAffectationInTheCreateRequestIsRejected() throws Exception {
        String body = """
                {"compte": {"nom": "B", "prenom": "K", "cin": "AB123456", "email": "dr@example.ma"},
                 "specialite": "Cardiologie", "affectations": [{"service_affectation": "Urgences"}]}
                """;
        mvc.perform(post(MEDECINS).with(manager()).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details[0].field").value("affectations[0].etablissement_id"));
    }

    @Test
    void nonNumericIdIsA400() throws Exception {
        mvc.perform(get(MEDECINS + "/abc").with(manager()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PARAMETER"));
    }

    // ------------------------------------------------------------------ role injection / paths

    @Test
    void roleInTheRequestBodyIsIgnoredTheEndpointFixesIt() throws Exception {
        when(compteSimpleService.create(eq(Role.CHERCHEUR), any())).thenReturn(compteResponse(5L, Role.CHERCHEUR));
        String body = """
                {"nom": "B", "prenom": "S", "cin": "AB123457", "email": "chercheur@example.ma", "password": "ignored-now",
                 "role": "MEDECIN", "statut_compte": "INACTIF", "id": 999}
                """;

        mvc.perform(post(CHERCHEURS).with(manager()).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "http://localhost" + CHERCHEURS + "/5"))
                .andExpect(jsonPath("$.roles[0]").value("CHERCHEUR"))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.password_hash").doesNotExist());

        ArgumentCaptor<CompteCreateRequest> request = ArgumentCaptor.forClass(CompteCreateRequest.class);
        verify(compteSimpleService).create(eq(Role.CHERCHEUR), request.capture());
        assertThat(request.getValue().email()).isEqualTo("chercheur@example.ma");
    }

    @Test
    void eachSimpleRoleControllerUsesItsOwnFixedRole() throws Exception {
        when(compteSimpleService.getById(any(), eq(1L))).thenAnswer(i -> compteResponse(1L, i.getArgument(0)));

        mvc.perform(get("/api/v1/ins/comptes/membres-comite-recherche/1").with(manager()))
                .andExpect(jsonPath("$.roles[0]").value("COMITE_RECHERCHE"));
        verify(compteSimpleService).getById(Role.COMITE_RECHERCHE, 1L);

        mvc.perform(get("/api/v1/ins/comptes/admins-pharmacie/1").with(manager()))
                .andExpect(jsonPath("$.roles[0]").value("ADMIN_PHARMACIE"));
        mvc.perform(get("/api/v1/ins/comptes/analystes-fraude/1").with(manager()))
                .andExpect(jsonPath("$.roles[0]").value("ANALYSTE_FRAUDE"));
        verify(compteSimpleService).getById(Role.ADMIN_PHARMACIE, 1L);
        verify(compteSimpleService).getById(Role.ANALYSTE_FRAUDE, 1L);
        mvc.perform(get("/api/v1/ins/comptes/agents-amo/1").with(manager()))
                .andExpect(jsonPath("$.roles[0]").value("AGENT_AMO"));
        verify(compteSimpleService).getById(Role.AGENT_AMO, 1L);
    }

    @Test
    void pharmacienResponseCarriesTheSeededInpe() throws Exception {
        when(pharmacienService.getById(1L)).thenReturn(new PharmacienResponse(compteResponse(1L, Role.PHARMACIEN), "INPE000000001"));

        mvc.perform(get("/api/v1/ins/comptes/pharmaciens/1").with(manager()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.compte.roles[0]").value("PHARMACIEN"))
                .andExpect(jsonPath("$.inpe").value("INPE000000001"));
    }

    @Test
    void medecinCrudAndAffectationPaths() throws Exception {
        MedecinResponse response = new MedecinResponse(compteResponse(7L, Role.MEDECIN), "INPE000000007", "ORD-7", "Cardiologie",
                List.of(new AffectationResponse(1L, "CHU_RABAT", "Cardiologie", StatutAffectation.ACTIVE)));
        when(medecinService.create(any(MedecinCreateRequest.class))).thenReturn(response);
        when(medecinService.getAll(any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(response), PageRequest.of(0, 20), 1));
        when(affectationService.listEtablissementsAutorises(Role.MEDECIN, 7L)).thenReturn(response.affectations());

        String body = """
                {"compte": {"nom": "B", "prenom": "K", "cin": "AB123456", "email": "dr@example.ma"},
                 "numero_ordre": "ORD-7", "specialite": "Cardiologie",
                 "affectations": [{"etablissement_id": "CHU_RABAT", "service_affectation": "Cardiologie"}]}
                """;
        mvc.perform(post(MEDECINS).with(manager()).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "http://localhost" + MEDECINS + "/7"))
                .andExpect(jsonPath("$.compte.id").value(7))
                .andExpect(jsonPath("$.numero_ordre").value("ORD-7"))
                .andExpect(jsonPath("$.affectations[0].etablissement_id").value("CHU_RABAT"));

        mvc.perform(get(MEDECINS).param("page", "0").param("size", "20").with(manager()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].compte.id").value(7))
                .andExpect(jsonPath("$.total_elements").value(1))
                .andExpect(jsonPath("$.total_pages").value(1));

        mvc.perform(get(MEDECINS + "/7/etablissements-autorises").with(manager()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].etablissement_id").value("CHU_RABAT"));

        mvc.perform(delete(MEDECINS + "/7").with(manager()))
                .andExpect(status().isNoContent());
        verify(medecinService).delete(7L);
    }

    // ------------------------------------------------------------------ helpers

    private static String compteJson(String email) {
        return """
                {"nom": "B", "prenom": "S", "cin": "AB123458", "email": "%s"}
                """.formatted(email);
    }

    private static CompteResponse compteResponse(Long id, Role role) {
        Instant now = Instant.parse("2026-11-29T10:00:00Z");
        return new CompteResponse(id, "B", "S", "AB123456", "x@example.ma", null, List.of(role), StatutCompte.ACTIF, now, now,
                "admin", "admin");
    }
}
