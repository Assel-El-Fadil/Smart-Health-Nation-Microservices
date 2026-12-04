package com.g1.msidentiteins.service.compte;

import com.g1.msidentiteins.entity.Pharmacien;
import com.g1.msidentiteins.entity.Role;
import com.g1.msidentiteins.entity.User;
import com.g1.msidentiteins.mapper.PharmacienMapperImpl;
import com.g1.msidentiteins.repository.PharmacienRepository;
import com.g1.msidentiteins.web.dto.compte.PharmacienResponse;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** PHARMACIEN accounts get a seeded INPE derived from the account id; removing the role deletes it. */
class PharmacienServiceTest {

    private final ServiceTestSupport t = new ServiceTestSupport();
    private final PharmacienRepository pharmaciens = mock(PharmacienRepository.class);
    private final PharmacienService service = new PharmacienService(t.comptes, pharmaciens,
            new PharmacienMapperImpl(t.compteMapper));

    @Test
    void createGeneratesTheInpeFromTheAccountId() {
        when(pharmaciens.save(any())).thenAnswer(i -> i.getArgument(0));

        PharmacienResponse response = service.create(ServiceTestSupport.compte("pharma@example.ma"));

        assertThat(response.inpe()).isEqualTo(Inpe.of(response.compte().id())).matches("INPE[0-9]{9}");
        assertThat(response.compte().roles()).containsExactly(Role.PHARMACIEN);
    }

    @Test
    void removingThePharmacienRoleOfAMultiRoleAccountDeletesItsInpeRow() {
        User user = ServiceTestSupport.user(5, Role.PHARMACIEN);
        user.addRole(Role.MEDECIN);
        when(t.users.findById(5L)).thenReturn(Optional.of(user));

        service.delete(5L);

        assertThat(user.getRoles()).containsExactly(Role.MEDECIN);
        verify(pharmaciens).deleteById(5L);
    }

    @Test
    void inpeFormatIsStable() {
        assertThat(Inpe.of(42L)).isEqualTo("INPE000000042");
        Pharmacien p = new Pharmacien();
        p.setInpe(Inpe.of(42L));
        assertThat(p.getInpe()).hasSize(13);
    }
}
