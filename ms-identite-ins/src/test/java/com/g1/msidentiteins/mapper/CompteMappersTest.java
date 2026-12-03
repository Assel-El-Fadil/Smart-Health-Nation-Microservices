package com.g1.msidentiteins.mapper;

import com.g1.msidentiteins.entity.AffectationEtablissement;
import com.g1.msidentiteins.entity.Medecin;
import com.g1.msidentiteins.entity.Role;
import com.g1.msidentiteins.entity.StatutAffectation;
import com.g1.msidentiteins.entity.StatutCompte;
import com.g1.msidentiteins.entity.User;
import com.g1.msidentiteins.web.dto.compte.CompteCreateRequest;
import com.g1.msidentiteins.web.dto.compte.CompteResponse;
import com.g1.msidentiteins.web.dto.compte.CompteUpdateRequest;
import com.g1.msidentiteins.web.dto.compte.MedecinResponse;
import com.g1.msidentiteins.web.dto.compte.MedecinUpdateRequest;
import org.junit.jupiter.api.Test;

import java.lang.reflect.RecordComponent;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CompteMappersTest {

    private final CompteMapperImpl compteMapper = new CompteMapperImpl();
    private final AffectationMapperImpl affectationMapper = new AffectationMapperImpl();
    private final MedecinMapperImpl medecinMapper = new MedecinMapperImpl(compteMapper, affectationMapper);

    @Test
    void createRequestMapsCommonFieldsButNeverServiceManagedOnes() {
        User user = compteMapper.toUser(new CompteCreateRequest("Alami", "Youssef", "A@Example.ma", "secret-123", "+2126"));

        assertThat(user.getNom()).isEqualTo("Alami");
        assertThat(user.getPrenom()).isEqualTo("Youssef");
        assertThat(user.getTelephone()).isEqualTo("+2126");
        // set by the service: id, role, status, hash, normalised email, audit
        assertThat(user.getId()).isNull();
        assertThat(user.getRoles()).isEmpty();
        assertThat(user.getPasswordHash()).isNull();
        assertThat(user.getEmail()).isNull();
        assertThat(user.getCreatedBy()).isNull();
    }

    @Test
    void responsesNeverContainThePasswordOrItsHash() {
        for (Class<?> dto : List.of(CompteResponse.class, MedecinResponse.class)) {
            assertThat(Arrays.stream(dto.getRecordComponents()).map(RecordComponent::getName))
                    .noneMatch(name -> name.toLowerCase().contains("password") || name.toLowerCase().contains("hash"));
        }
        User user = user();
        assertThat(compteMapper.toResponse(user).toString()).doesNotContain("{bcrypt}");
    }

    @Test
    void responseCarriesTheCommonFields() {
        CompteResponse response = compteMapper.toResponse(user());

        assertThat(response.id()).isEqualTo(42L);
        assertThat(response.email()).isEqualTo("dr@example.ma");
        assertThat(response.roles()).containsExactly(Role.MEDECIN);
        assertThat(response.statutCompte()).isEqualTo(StatutCompte.ACTIF);
        assertThat(response.createdBy()).isEqualTo("admin");
    }

    @Test
    void partialUpdateIgnoresNullFields() {
        User user = user();

        compteMapper.updateUser(new CompteUpdateRequest(null, "Salma", null, null, null), user);

        assertThat(user.getNom()).isEqualTo("Benali");      // unchanged
        assertThat(user.getPrenom()).isEqualTo("Salma");    // updated
        assertThat(user.getTelephone()).isEqualTo("+212600000000");
        assertThat(user.getEmail()).isEqualTo("dr@example.ma");
        assertThat(user.getPasswordHash()).isEqualTo("{bcrypt}hash");
    }

    @Test
    void roleMapperReusesTheCompteMappingAndIgnoresNullsOnUpdate() {
        Medecin medecin = new Medecin();
        medecin.setUser(user());
        medecin.setUserId(42L);
        medecin.setNumeroOrdre("ORD-1");
        medecin.setSpecialite("Cardiologie");
        AffectationEtablissement affectation = new AffectationEtablissement();
        affectation.setId(1L);
        affectation.setEtablissementId("CHU_RABAT");
        affectation.setStatut(StatutAffectation.ACTIVE);

        MedecinResponse response = medecinMapper.toResponse(medecin, List.of(affectation));
        assertThat(response.compte().id()).isEqualTo(42L);
        assertThat(response.compte().email()).isEqualTo("dr@example.ma");
        assertThat(response.affectations()).extracting(a -> a.etablissementId()).containsExactly("CHU_RABAT");

        medecinMapper.update(new MedecinUpdateRequest(null, null, "Neurologie"), medecin);
        assertThat(medecin.getSpecialite()).isEqualTo("Neurologie");
        assertThat(medecin.getNumeroOrdre()).isEqualTo("ORD-1");   // null in the request -> unchanged
        assertThat(medecin.getUser()).isNotNull();                  // key fields never touched
    }

    private static User user() {
        User user = new User();
        user.setId(42L);
        user.setNom("Benali");
        user.setPrenom("Karim");
        user.setEmail("dr@example.ma");
        user.setPasswordHash("{bcrypt}hash");
        user.setTelephone("+212600000000");
        user.addRole(Role.MEDECIN);
        user.setStatutCompte(StatutCompte.ACTIF);
        user.setCreatedAt(Instant.parse("2026-11-29T10:00:00Z"));
        user.setUpdatedAt(Instant.parse("2026-11-29T10:00:00Z"));
        user.setCreatedBy("admin");
        return user;
    }
}
