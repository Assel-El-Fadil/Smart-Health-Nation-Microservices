package com.g3.msrecherche.service;

import com.g3.msrecherche.dto.comite.DemandeResumeResponse;
import com.g3.msrecherche.entity.Projet;
import com.g3.msrecherche.entity.StatutProjet;
import com.g3.msrecherche.repository.DecisionComiteRepository;
import com.g3.msrecherche.repository.ProjetRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ComiteServiceTest {

    @Mock
    private ProjetRepository projetRepository;

    @Mock
    private DecisionComiteRepository decisionComiteRepository;

    @InjectMocks
    private ComiteService service;

    @Test
    void sansFiltreToutesLesDemandesSontListees() {
        List<StatutProjet> tous = Arrays.asList(StatutProjet.values());
        when(projetRepository.findByStatutInOrderByDateSoumissionAsc(tous))
                .thenReturn(List.of(projet(1L, StatutProjet.SOUMIS), projet(2L, StatutProjet.ACCEPTE)));

        List<DemandeResumeResponse> demandes = service.listerDemandes(null);

        assertThat(demandes).extracting(DemandeResumeResponse::id).containsExactly(1L, 2L);
        verify(projetRepository).findByStatutInOrderByDateSoumissionAsc(tous);
    }

    @Test
    void uneListeVideEquivautASansFiltre() {
        List<StatutProjet> tous = Arrays.asList(StatutProjet.values());
        when(projetRepository.findByStatutInOrderByDateSoumissionAsc(tous)).thenReturn(List.of());

        assertThat(service.listerDemandes(List.of())).isEmpty();
        verify(projetRepository).findByStatutInOrderByDateSoumissionAsc(tous);
    }

    @Test
    void leFiltreDeStatutEstTransmisAuRepository() {
        List<StatutProjet> aExaminer = List.of(StatutProjet.SOUMIS, StatutProjet.EN_EVALUATION);
        when(projetRepository.findByStatutInOrderByDateSoumissionAsc(aExaminer))
                .thenReturn(List.of(projet(3L, StatutProjet.EN_EVALUATION)));

        List<DemandeResumeResponse> demandes = service.listerDemandes(aExaminer);

        assertThat(demandes).singleElement().satisfies(d -> {
            assertThat(d.id()).isEqualTo(3L);
            assertThat(d.statut()).isEqualTo(StatutProjet.EN_EVALUATION);
        });
    }

    private static Projet projet(Long id, StatutProjet statut) {
        Projet projet = new Projet();
        ReflectionTestUtils.setField(projet, "id", id);
        projet.setTitre("Projet " + id);
        projet.setDescription("Description");
        projet.setChercheurId("chercheur-" + id);
        projet.setStatut(statut);
        return projet;
    }
}
