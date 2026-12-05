package com.g1.msidentiteins.service.compte;

import com.g1.msidentiteins.entity.AffectationEtablissement;
import com.g1.msidentiteins.entity.Role;
import com.g1.msidentiteins.entity.StatutAffectation;
import com.g1.msidentiteins.entity.StatutCompte;
import com.g1.msidentiteins.entity.User;
import com.g1.msidentiteins.web.dto.compte.AffectationRequest;
import com.g1.msidentiteins.web.dto.compte.AffectationUpdateRequest;
import com.g1.msidentiteins.web.dto.compte.CompteResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.http.HttpStatus;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AffectationAndSimpleAccountRulesTest {

    private final ServiceTestSupport t = new ServiceTestSupport();

    // ------------------------------------------------------------------ RECEPTIONNISTE

    @Test
    void receptionistCannotGetASecondActiveAffectation() {
        User receptionniste = ServiceTestSupport.user(1, Role.RECEPTIONNISTE);
        when(t.users.findById(1L)).thenReturn(Optional.of(receptionniste));
        when(t.affectationRepository.countByUserIdAndRoleAndStatut(1L, Role.RECEPTIONNISTE, StatutAffectation.ACTIVE)).thenReturn(1L);

        ServiceTestSupport.assertApiError(() -> t.affectations.add(Role.RECEPTIONNISTE, 1L,
                        new AffectationRequest("CHU_FES", null, null)),
                HttpStatus.CONFLICT, "AFFECTATION_ACTIVE_EXISTANTE");
        verify(t.affectationRepository, never()).save(any());
    }

    @Test
    void receptionistCanHaveInactiveAffectationsNextToTheActiveOne() {
        when(t.users.findById(1L)).thenReturn(Optional.of(ServiceTestSupport.user(1, Role.RECEPTIONNISTE)));
        when(t.affectationRepository.countByUserIdAndRoleAndStatut(1L, Role.RECEPTIONNISTE, StatutAffectation.ACTIVE)).thenReturn(1L);

        var response = t.affectations.add(Role.RECEPTIONNISTE, 1L,
                new AffectationRequest("CHU_FES", null, StatutAffectation.INACTIVE));

        assertThat(response.statut()).isEqualTo(StatutAffectation.INACTIVE);
    }

    @Test
    void reactivatingAnAffectationIsRejectedWhenAnotherIsActive() {
        when(t.users.findById(1L)).thenReturn(Optional.of(ServiceTestSupport.user(1, Role.RECEPTIONNISTE)));
        AffectationEtablissement inactive = new AffectationEtablissement();
        inactive.setId(5L);
        inactive.setUserId(1L);
        inactive.setEtablissementId("CHU_FES");
        inactive.setStatut(StatutAffectation.INACTIVE);
        when(t.affectationRepository.findByIdAndUserIdAndRole(5L, 1L, Role.RECEPTIONNISTE)).thenReturn(Optional.of(inactive));
        when(t.affectationRepository.countByUserIdAndRoleAndStatut(1L, Role.RECEPTIONNISTE, StatutAffectation.ACTIVE)).thenReturn(2L);

        ServiceTestSupport.assertApiError(() -> t.affectations.update(Role.RECEPTIONNISTE, 1L, 5L,
                        new AffectationUpdateRequest(null, StatutAffectation.ACTIVE)),
                HttpStatus.CONFLICT, "AFFECTATION_ACTIVE_EXISTANTE");
    }

    // ------------------------------------------------------------------ DECLARANT_HOPITAL / MEDECIN

    @Test
    void declarantServiceMustBeDsiRssiOrSocLocal() {
        when(t.users.findById(2L)).thenReturn(Optional.of(ServiceTestSupport.user(2, Role.DECLARANT_HOPITAL)));

        ServiceTestSupport.assertApiError(() -> t.affectations.add(Role.DECLARANT_HOPITAL, 2L,
                        new AffectationRequest("CHU_RABAT", "Cardiologie", null)),
                HttpStatus.BAD_REQUEST, "SERVICE_AFFECTATION_INVALIDE");
        ServiceTestSupport.assertApiError(() -> t.affectations.add(Role.DECLARANT_HOPITAL, 2L,
                        new AffectationRequest("CHU_RABAT", null, null)),
                HttpStatus.BAD_REQUEST, "SERVICE_AFFECTATION_INVALIDE");
    }

    @Test
    void declarantServiceIsNormalisedToTheEnumName() {
        when(t.users.findById(2L)).thenReturn(Optional.of(ServiceTestSupport.user(2, Role.DECLARANT_HOPITAL)));

        var response = t.affectations.add(Role.DECLARANT_HOPITAL, 2L, new AffectationRequest("CHU_RABAT", " soc_local ", null));

        assertThat(response.serviceAffectation()).isEqualTo("SOC_LOCAL");
    }

    @Test
    void doctorAffectationNeedsAService() {
        when(t.users.findById(3L)).thenReturn(Optional.of(ServiceTestSupport.user(3, Role.MEDECIN)));

        ServiceTestSupport.assertApiError(() -> t.affectations.add(Role.MEDECIN, 3L,
                        new AffectationRequest("CHU_RABAT", "  ", null)),
                HttpStatus.BAD_REQUEST, "SERVICE_AFFECTATION_INVALIDE");
    }

    @Test
    void sameEtablissementTwiceIsRejected() {
        User medecin = ServiceTestSupport.user(3, Role.MEDECIN);

        ServiceTestSupport.assertApiError(() -> t.affectations.addAll(medecin, Role.MEDECIN, List.of(
                        new AffectationRequest("CHU_RABAT", "Cardiologie", null),
                        new AffectationRequest("CHU_RABAT", "Urgences", null))),
                HttpStatus.CONFLICT, "AFFECTATION_EN_DOUBLE");

        when(t.affectationRepository.existsByUserIdAndRoleAndEtablissementId(3L, Role.MEDECIN, "CHU_CASA")).thenReturn(true);
        ServiceTestSupport.assertApiError(() -> t.affectations.addAll(medecin, Role.MEDECIN, List.of(
                        new AffectationRequest("CHU_CASA", "Cardiologie", null))),
                HttpStatus.CONFLICT, "AFFECTATION_EN_DOUBLE");
    }

    @ParameterizedTest
    @EnumSource(value = Role.class, names = {"AGENT_AGENCE", "MEMBRE_COMITE_CERT", "ANALYSTE_CERT", "CHERCHEUR",
            "COMITE_RECHERCHE", "PHARMACIEN", "AGENT_AMO"})
    void otherRolesCannotHaveAffectations(Role role) {
        ServiceTestSupport.assertApiError(() -> t.affectations.addAll(ServiceTestSupport.user(4, role), role,
                        List.of(new AffectationRequest("CHU_RABAT", "x", null))),
                HttpStatus.UNPROCESSABLE_ENTITY, "AFFECTATION_NON_AUTORISEE");
    }

    @Test
    void affectationOfAnAccountWithAnotherRoleIsNotFound() {
        when(t.users.findById(3L)).thenReturn(Optional.of(ServiceTestSupport.user(3, Role.MEDECIN)));

        ServiceTestSupport.assertApiError(() -> t.affectations.list(Role.DECLARANT_HOPITAL, 3L),
                HttpStatus.NOT_FOUND, "COMPTE_INTROUVABLE");
    }

    // ------------------------------------------------------------------ authorised établissements

    @Test
    void authorisedEtablissementsAreTheActiveAffectationsOfAnActiveAccount() {
        User medecin = ServiceTestSupport.user(3, Role.MEDECIN);
        AffectationEtablissement active = new AffectationEtablissement();
        active.setId(1L);
        active.setEtablissementId("CHU_RABAT");
        active.setStatut(StatutAffectation.ACTIVE);
        when(t.users.findById(3L)).thenReturn(Optional.of(medecin));
        when(t.affectationRepository.findAllByUserIdAndStatut(3L, StatutAffectation.ACTIVE)).thenReturn(List.of(active));

        assertThat(t.affectations.listEtablissementsAutorises(3L))
                .extracting(a -> a.etablissementId()).containsExactly("CHU_RABAT");

        medecin.setStatutCompte(StatutCompte.INACTIF);
        assertThat(t.affectations.listEtablissementsAutorises(3L)).isEmpty();
    }

    // ------------------------------------------------------------------ CompteSimpleService

    @ParameterizedTest
    @EnumSource(value = Role.class, names = {"MEDECIN", "DECLARANT_HOPITAL", "RECEPTIONNISTE", "AGENT_AGENCE",
            "MEMBRE_COMITE_CERT", "ANALYSTE_CERT", "PATIENT"})
    void simpleAccountServiceRejectsRolesWithTheirOwnTableOrRules(Role role) {
        CompteSimpleService service = new CompteSimpleService(t.comptes, t.users, t.compteMapper);

        ServiceTestSupport.assertApiError(() -> service.create(role, ServiceTestSupport.compte("x@example.ma")),
                HttpStatus.UNPROCESSABLE_ENTITY, "ROLE_NON_SUPPORTE");
        verify(t.users, never()).save(any());
    }

    @Test
    void simpleAccountIsCreatedWithTheGivenRoleOnly() {
        CompteSimpleService service = new CompteSimpleService(t.comptes, t.users, t.compteMapper);

        CompteResponse response = service.create(Role.CHERCHEUR, ServiceTestSupport.compte("Chercheur@Example.ma"));

        assertThat(response.roles()).containsExactly(Role.CHERCHEUR);
        assertThat(response.email()).isEqualTo("chercheur@example.ma");
        assertThat(response.statutCompte()).isEqualTo(StatutCompte.ACTIF);
        verify(t.users).existsByEmailIgnoreCase(eq("chercheur@example.ma"));
    }
}
