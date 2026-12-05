package ma.healthnation.pharmacy.service;

import ma.healthnation.pharmacy.config.DispensationSettings;
import ma.healthnation.pharmacy.integration.DispensationClients;
import ma.healthnation.pharmacy.repository.DispensationRepository;

import java.sql.ResultSet;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import static ma.healthnation.pharmacy.dto.DispensationContracts.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class DispensationServiceTest {
    private final DispensationClients clients = mock(DispensationClients.class);
    private final JdbcTemplate db = mock(JdbcTemplate.class);
    private final TransactionTemplate tx = mock(TransactionTemplate.class);
    private final ObjectMapper json = new ObjectMapper();
    private final DispensationService service = new DispensationService(clients,
            new DispensationSettings(null, null, null, Map.of("42", "office-1"), Map.of(), Map.of()), new DispensationRepository(db), tx, json);
    private final Jwt jwt = Jwt.withTokenValue("test")
            .header("alg", "RS256").issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(60))
            .claim("uid", "42").claim("roles", List.of("ADMIN_PHARMACIE", "PHARMACIEN"))
            .claim("inpe", "demo-inpe").build();

    @Test
    void closedRightsStillCreateAContext() {
        when(clients.identify(jwt, Map.of("cnie", "DEMO1")))
                .thenReturn(new DispensationClients.Identity("DEMO-INS-1", null, false));

        Eligibility result = service.identify(jwt, new Identify("DEMO1"));

        assertFalse(result.droitsOuverts());
        assertNotNull(result.contextId());
        verifyNoInteractions(db);
    }

    @Test
    @SuppressWarnings("unchecked")
    void closedRightsAllowDpiWriteWithoutPricesOrAmoBilling() throws Exception {
        Confirm request = confirmation(1);
        var resultSet = mock(ResultSet.class);
        when(resultSet.getObject(2, OffsetDateTime.class)).thenReturn(OffsetDateTime.now());
        when(resultSet.getString(3)).thenReturn("EN_ATTENTE", "ENREGISTREE");
        when(db.update(startsWith("insert into dispensation_transaction"),
                eq(request.dispensationId()), eq("42"), eq("office-1"), anyString(), eq(1)))
                .thenAnswer(call -> {
                    when(resultSet.getString(1)).thenReturn(call.getArgument(4, String.class));
                    return 1;
                });
        when(db.query(anyString(), any(RowMapper.class), eq(request.dispensationId()), eq("42"), eq("office-1")))
                .thenAnswer(call -> List.of(call.<RowMapper<?>>getArgument(1).mapRow(resultSet, 0)));
        when(tx.execute(any())).thenAnswer(call -> call.<TransactionCallback<?>>getArgument(0).doInTransaction(null));
        when(clients.dispense(eq(jwt), eq(request.dispensationId() + "-1"), any())).thenReturn("ENREGISTREE");
        when(db.queryForList(anyString(), eq(String.class), eq(request.dispensationId()))).thenReturn(List.of("HORS_AMO"));

        Status result = service.confirm(jwt, request);

        assertEquals("ENREGISTREE", result.dpi());
        assertEquals("HORS_AMO", result.facturation());
        verify(clients).dispense(eq(jwt), eq(request.dispensationId() + "-1"),
                argThat(resource -> resource.path("quantity").path("value").asInt() == 1));
        verify(clients, never()).bill(any(), anyString(), anyMap());
        verify(db).update(contains("'HORS_AMO'"), eq(request.dispensationId()));
    }

    @Test
    void zeroDispensedQuantityDoesNotSendAnything() {
        Confirm request = confirmation(0);

        assertEquals(422, assertThrows(ResponseStatusException.class, () -> service.confirm(jwt, request))
                .getStatusCode().value());
        verify(clients, never()).dispense(any(), anyString(), any());
        verify(clients, never()).bill(any(), anyString(), anyMap());
        verifyNoInteractions(db);
    }

    private Confirm confirmation(int quantity) {
        when(clients.identify(jwt, Map.of("cnie", "DEMO1")))
                .thenReturn(new DispensationClients.Identity("DEMO-INS-1", "CNOPS", true));
        when(clients.identify(jwt, Map.of("ins", "DEMO-INS-1")))
                .thenReturn(new DispensationClients.Identity("DEMO-INS-1", null, false));
        when(clients.read(jwt, "DEMO-INS-1", "ORD-1")).thenReturn(new DpiPrescription(
                new Prescription("ORD-1", List.of(new PrescriptionLine("ORD-1", null, "Demo", null, null, null))),
                "Patient/demo", json.createObjectNode().put("text", "Demo"), null));
        return new Confirm(UUID.randomUUID(), service.identify(jwt, new Identify("DEMO1")).contextId(),
                "ORD-1", List.of(new SelectedLine("ORD-1", quantity)));
    }
}
