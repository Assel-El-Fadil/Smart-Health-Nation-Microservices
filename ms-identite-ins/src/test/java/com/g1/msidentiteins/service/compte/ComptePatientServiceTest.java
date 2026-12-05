package com.g1.msidentiteins.service.compte;

import com.g1.msidentiteins.entity.ComptePatient;
import com.g1.msidentiteins.entity.IdentityStatus;
import com.g1.msidentiteins.entity.Patient;
import com.g1.msidentiteins.entity.Role;
import com.g1.msidentiteins.entity.User;
import com.g1.msidentiteins.repository.ComptePatientRepository;
import com.g1.msidentiteins.repository.PatientRepository;
import com.g1.msidentiteins.web.dto.compte.ComptePatientCreateRequest;
import com.g1.msidentiteins.web.dto.compte.ComptePatientResponse;
import com.g1.msidentiteins.web.dto.compte.ComptePatientUpdateRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static com.g1.msidentiteins.service.compte.ServiceTestSupport.assertApiError;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * PATIENT accounts: created from an MPI identity (name and CIN copied from it), one account per
 * identity, the INS follows merges, and a receptionist cannot change a multi-role account.
 */
class ComptePatientServiceTest {

    private final ServiceTestSupport t = new ServiceTestSupport();
    private final ComptePatientRepository comptesPatient = mock(ComptePatientRepository.class);
    private final PatientRepository patients = mock(PatientRepository.class);
    private final PatientInsService insService = new PatientInsService(comptesPatient, patients);
    private final ComptePatientService service = new ComptePatientService(t.comptes, comptesPatient, patients,
            insService, t.compteMapper, new CurrentActor());

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void createCopiesNameAndCinFromTheIdentity() {
        Patient identity = identity(7L, "INS-MA-0007", "ab123456", IdentityStatus.QUALIFIEE, null);
        when(patients.findByIns("INS-MA-0007")).thenReturn(Optional.of(identity));
        when(comptesPatient.save(any())).thenAnswer(i -> i.getArgument(0));

        ComptePatientResponse response = service.create(
                new ComptePatientCreateRequest(" ins-ma-0007 ", "Salma@Example.ma", "+212611111111"));

        assertThat(response.ins()).isEqualTo("INS-MA-0007");
        assertThat(response.compte().roles()).containsExactly(Role.PATIENT);
        assertThat(response.compte().cin()).isEqualTo("AB123456");
        assertThat(response.compte().nom()).isEqualTo("Bennani");
        assertThat(response.compte().email()).isEqualTo("salma@example.ma");
    }

    @Test
    void identityMustExistNotBeMergedHaveACnieAndNoAccountYet() {
        assertApiError(() -> service.create(request("INS-NONE")), HttpStatus.NOT_FOUND, "IDENTITE_INTROUVABLE");

        Patient merged = identity(1L, "INS-OLD", "AB111111", IdentityStatus.FUSIONNEE, "INS-NEW");
        when(patients.findByIns("INS-OLD")).thenReturn(Optional.of(merged));
        when(patients.findByIns("INS-NEW")).thenReturn(Optional.of(identity(2L, "INS-NEW", "AB111111", IdentityStatus.QUALIFIEE, null)));
        assertApiError(() -> service.create(request("INS-OLD")), HttpStatus.UNPROCESSABLE_ENTITY, "IDENTITE_FUSIONNEE");

        when(patients.findByIns("INS-PROV")).thenReturn(Optional.of(identity(3L, "INS-PROV", null, IdentityStatus.PROVISOIRE, null)));
        assertApiError(() -> service.create(request("INS-PROV")), HttpStatus.UNPROCESSABLE_ENTITY, "IDENTITE_SANS_CNIE");

        when(patients.findByIns("INS-TAKEN")).thenReturn(Optional.of(identity(4L, "INS-TAKEN", "AB444444", IdentityStatus.QUALIFIEE, null)));
        when(comptesPatient.existsByPatientId(4L)).thenReturn(true);
        assertApiError(() -> service.create(request("INS-TAKEN")), HttpStatus.CONFLICT, "IDENTITE_DEJA_LIEE");

        verify(comptesPatient, never()).save(any());
    }

    @Test
    void insFollowsTheMergeChain() {
        Patient a = identity(1L, "INS-A", "AB111111", IdentityStatus.FUSIONNEE, "INS-B");
        Patient b = identity(2L, "INS-B", "AB111111", IdentityStatus.FUSIONNEE, "INS-C");
        Patient c = identity(3L, "INS-C", "AB111111", IdentityStatus.QUALIFIEE, null);
        when(patients.findByIns("INS-B")).thenReturn(Optional.of(b));
        when(patients.findByIns("INS-C")).thenReturn(Optional.of(c));

        assertThat(insService.currentIns(a)).isEqualTo("INS-C");
        assertThat(insService.currentIns(c)).isEqualTo("INS-C");
    }

    @Test
    void receptionistCannotChangeAnAccountThatHasOtherRoles() {
        User user = ServiceTestSupport.user(5, Role.PATIENT);
        user.addRole(Role.MEDECIN);
        linkedAccount(user);
        authenticate("ROLE_RECEPTIONNISTE");

        assertApiError(() -> service.update(5L, new ComptePatientUpdateRequest("thief@example.ma", null)),
                HttpStatus.FORBIDDEN, "COMPTE_RESERVE_ADMINISTRATEUR");
        assertThat(user.getEmail()).isEqualTo("user5@example.ma");

        authenticate("ROLE_SUPER_ADMIN");
        service.update(5L, new ComptePatientUpdateRequest("new@example.ma", null));
        assertThat(user.getEmail()).isEqualTo("new@example.ma");
    }

    @Test
    void receptionistCanChangeAPatientOnlyAccount() {
        User user = ServiceTestSupport.user(6, Role.PATIENT);
        linkedAccount(user);
        authenticate("ROLE_RECEPTIONNISTE");

        ComptePatientResponse response = service.update(6L, new ComptePatientUpdateRequest("NEW@example.ma", "+212622222222"));

        assertThat(response.compte().email()).isEqualTo("new@example.ma");
        assertThat(response.compte().telephone()).isEqualTo("+212622222222");
    }

    @Test
    void removingThePatientRoleOfAMultiRoleAccountDeletesTheLink() {
        User user = ServiceTestSupport.user(8, Role.PATIENT);
        user.addRole(Role.MEDECIN);
        when(t.users.findById(8L)).thenReturn(Optional.of(user));

        service.delete(8L);

        assertThat(user.getRoles()).containsExactly(Role.MEDECIN);
        verify(comptesPatient).deleteById(8L);
    }

    private void linkedAccount(User user) {
        ComptePatient compte = new ComptePatient();
        compte.setUser(user);
        compte.setPatient(identity(50L, "INS-LINK", "AB555555", IdentityStatus.QUALIFIEE, null));
        when(t.users.findById(user.getId())).thenReturn(Optional.of(user));
        when(comptesPatient.findWithUserByUserId(user.getId())).thenReturn(Optional.of(compte));
    }

    private static void authenticate(String... authorities) {
        TestingAuthenticationToken auth = new TestingAuthenticationToken("actor", null, authorities);
        auth.setAuthenticated(true);
        SecurityContextHolder.getContext().setAuthentication(auth);
    }

    private static ComptePatientCreateRequest request(String ins) {
        return new ComptePatientCreateRequest(ins, "p@example.ma", null);
    }

    private static Patient identity(Long id, String ins, String cnie, IdentityStatus statut, String mergedInto) {
        Patient patient = new Patient();
        ReflectionTestUtils.setField(patient, "id", id);
        patient.setIns(ins);
        patient.setCnie(cnie);
        patient.setNom("Bennani");
        patient.setPrenom("Salma");
        patient.setStatut(statut);
        patient.setMergedIntoIns(mergedInto);
        return patient;
    }
}
