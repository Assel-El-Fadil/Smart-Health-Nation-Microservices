package com.g3.msrecherche.service;

import com.g3.msrecherche.entity.Projet;
import com.g3.msrecherche.exception.IntegrationUnavailableException;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.TestingAuthenticationToken;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CohorteServiceTest {

    private final ProjectAccessService projectAccess = mock(ProjectAccessService.class);
    private final AuditService auditService = mock(AuditService.class);
    private final CohorteService service = new CohorteService(projectAccess, auditService);

    @Test
    void auditsAndReportsTheMissingCohortDataContractInsteadOfReturningMockStats() {
        var authentication = new TestingAuthenticationToken(
                "researcher-1",
                null,
                "ROLE_CHERCHEUR");
        when(projectAccess.requireAcceptedProject(8L, authentication)).thenReturn(new Projet());

        assertThatThrownBy(() -> service.statistiquesCohorte(8L, authentication))
                .isInstanceOf(IntegrationUnavailableException.class)
                .hasMessageContaining("contrat de statistiques par cohorte");

        verify(auditService).tracer(
                authentication,
                "CONSULTATION_STATISTIQUES_COHORTE",
                "projet:8",
                "Consultation demandée; source cohorte indisponible.");
    }
}
