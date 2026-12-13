package ma.healthnation.pharmacy.service;

import ma.healthnation.pharmacy.config.DispensationSettings;
import ma.healthnation.pharmacy.controller.PharmacyActorContextResolver;
import ma.healthnation.pharmacy.repository.PharmacyAssignmentRepository;
import ma.healthnation.pharmacy.integration.DispensationClients;
import ma.healthnation.pharmacy.repository.DispensationRepository;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import ma.healthnation.pharmacy.entity.DispensationTransaction;
import ma.healthnation.pharmacy.repository.DispensationBillingRepository;
import java.util.UUID;
import ma.healthnation.pharmacy.entity.MedicationEntity;
import ma.healthnation.pharmacy.entity.PharmacySector;
import ma.healthnation.pharmacy.repository.MedicationRepository;
import ma.healthnation.pharmacy.repository.DispensationOutboxRepository;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.security.oauth2.jwt.Jwt;
import java.util.function.Consumer;
import org.springframework.transaction.TransactionStatus;
import org.mockito.ArgumentCaptor;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import static ma.healthnation.pharmacy.dto.DispensationContracts.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class DispensationServiceTest {
    private final DispensationClients clients = mock(DispensationClients.class);
    private final DispensationRepository repository = mock(DispensationRepository.class);
    private final DispensationBillingRepository billing = mock(DispensationBillingRepository.class);
    private final TransactionTemplate tx = mock(TransactionTemplate.class);
    private final ObjectMapper json = new ObjectMapper();
    private static final String OFFICE = "PHARM-TET-012";
    private static final String INS = "INS-MA-2026-77120345";
    private static final String REF = "pres-108";
    private final PharmacyAssignmentRepository assignments = mock();
    private final DispensationOutboxRepository outbox = mock(DispensationOutboxRepository.class);
    private final MedicationRepository catalog = mock(MedicationRepository.class);
    private final InventoryDebitService inventory = mock(InventoryDebitService.class);
    private final UUID medicationId = UUID.randomUUID();
    private final DispensationService service = new DispensationService(clients, repository, billing, outbox, catalog, inventory, tx, json,
            new PharmacyActorContextResolver(mock(DispensationSettings.class), assignments, false));
    private final Jwt jwt = Jwt.withTokenValue("test")
            .header("alg", "RS256").issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(60))
            .claim("uid", "42").claim("roles", List.of("ADMIN_PHARMACIE", "PHARMACIEN"))
            .claim("inpe", "INPE000000087").build();

    private void office(PharmacySector sector) {
        when(assignments.accessibleOffices("42", "INPE000000087"))
                .thenReturn(List.of(new PharmacyAssignmentRepository.Office(OFFICE, "Demo", sector)));
    }

    @Test
    void closedRightsStillCreateAContext() {
        office(PharmacySector.PRIVATE);
        when(clients.identify(jwt, Map.of("cnie", "DEMO1")))
                .thenReturn(new DispensationClients.Identity("DEMO-INS-1", null, false));

        Eligibility result = service.identify(jwt, null, new Identify("DEMO1"));

        assertFalse(result.droitsOuverts());
        assertNotNull(result.contextId());
        verifyNoInteractions(repository, billing);
    }

    private void prepare(Confirm request, String code, BigDecimal price) {
        UUID id = request.dispensationId();
        var row = mock(DispensationTransaction.class);
        when(row.confirmedAt()).thenReturn(Instant.parse("2026-12-12T10:15:00Z"));
        doAnswer(call -> {
            when(row.hash()).thenReturn(call.getArgument(3, String.class));
            return null;
        }).when(repository).create(eq(id), eq("42"), eq(OFFICE), anyString());
        when(repository.findForUpdateByIdAndActorUidAndOfficeCode(id, "42", OFFICE))
                .thenReturn(Optional.of(row));
        when(repository.findByIdAndActorUidAndOfficeCode(id, "42", OFFICE))
                .thenReturn(Optional.empty(), Optional.of(row), Optional.of(row), Optional.of(row));
        when(outbox.status(id)).thenReturn(Optional.empty(), Optional.of("EN_ATTENTE"), Optional.of("EN_ATTENTE"));
        when(catalog.findForDispensation(medicationId)).thenReturn(Optional.of(new MedicationEntity(medicationId,
                "CIP", "demo", "Amlodipine", null, "5 mg", "comprimé", "C08CA01", "comprimé", null,
                true, true, code, price)));
        doAnswer(call -> {
            call.<Consumer<TransactionStatus>>getArgument(0).accept(null);
            return null;
        }).when(tx).executeWithoutResult(any());
    }

    @ParameterizedTest
    @EnumSource(PharmacySector.class)
    void bothSectorsQueueTheAgreedEventOnceEvenWithClosedRights(PharmacySector sector) throws Exception {
        office(sector);
        Confirm request = confirmation(30, new ExpectedBilling("G1-PRD-000123", new BigDecimal("12.5")));
        UUID id = request.dispensationId();
        prepare(request, "G1-PRD-000123", new BigDecimal("12.50"));
        Status result = service.confirm(jwt, null, request);
        Status replay = service.confirm(jwt, null, request);

        assertEquals("EN_ATTENTE", result.publication());
        assertEquals(result, replay);
        assertEquals("NON_COMMUNIQUE", result.dpi());
        assertEquals("NON_COMMUNIQUE", result.facturation());
        var payload = ArgumentCaptor.forClass(String.class);
        verify(outbox).add(eq(id), eq(REF), eq(sector), payload.capture());
        assertEquals(json.readTree(getClass().getResource("/medication-dispense-g1.json")), json.readTree(payload.getValue()));
        verify(inventory).debit(id, OFFICE, "42", List.of(new InventoryDebitService.Line(medicationId, 30)));
        verify(catalog).findForDispensation(medicationId);
        verify(clients).identify(jwt, Map.of("cnie", "DEMO1"));
        verify(clients).read(jwt, OFFICE, INS, REF);
        verifyNoMoreInteractions(clients);
        verifyNoInteractions(billing);
    }

    @Test
    void partialRemiseUsesActualQuantityAndExactCentsWithoutClientQuote() throws Exception {
        office(PharmacySector.PUBLIC);
        Confirm request = confirmation(3, null);
        prepare(request, "G1-A", new BigDecimal("0.07"));
        service.confirm(jwt, null, request);
        var payload = ArgumentCaptor.forClass(String.class);
        verify(outbox).add(eq(request.dispensationId()), eq(REF), eq(PharmacySector.PUBLIC), payload.capture());
        var event = json.readTree(payload.getValue());
        assertEquals(3, event.at("/quantity/value").asInt());
        assertEquals(new BigDecimal("0.21"), event.at("/extension/0/extension/1/valueMoney/value").decimalValue());
        assertFalse(json.valueToTree(request.lines().getFirst()).has("expectedBilling"));
    }

    @Test
    void missingMappingDoesNotDebitOrQueue() {
        rejectBilling(null, null, 422);
    }

    @Test
    void stalePriceDoesNotDebitOrQueue() {
        rejectBilling("G1-A", new BigDecimal("1.01"), 409);
    }

    @Test
    void changedProductCodeDoesNotDebitOrQueue() {
        rejectBilling("G1-B", BigDecimal.ONE, 409);
    }

    @Test
    void amountTooLargeForG1DoesNotDebitOrQueue() {
        rejectBilling("G1-A", new BigDecimal("9999999999.99"), 422);
    }

    private void rejectBilling(String code, BigDecimal price, int status) {
        office(PharmacySector.PRIVATE);
        Confirm request = confirmation(2, status == 409 ? new ExpectedBilling("G1-A", BigDecimal.ONE) : null);
        prepare(request, code, price);
        assertEquals(status, assertThrows(ResponseStatusException.class, () -> service.confirm(jwt, null, request))
                .getStatusCode().value());
        verifyNoInteractions(inventory, billing);
        verify(outbox, never()).add(any(), any(), any(), any());
    }

    @Test
    void zeroDispensedQuantityDoesNotSendAnything() {
        office(PharmacySector.PRIVATE);
        Confirm request = confirmation(0, null);

        assertEquals(422, assertThrows(ResponseStatusException.class, () -> service.confirm(jwt, null, request))
                .getStatusCode().value());
        verify(repository, never()).create(any(), anyString(), anyString(), anyString());
        verifyNoInteractions(outbox, inventory, billing);
    }

    private Confirm confirmation(int quantity, ExpectedBilling expected) {
        when(clients.identify(jwt, Map.of("cnie", "DEMO1")))
                .thenReturn(new DispensationClients.Identity(INS, null, false));
        when(clients.read(jwt, OFFICE, INS, REF)).thenReturn(new DpiPrescription(
                new Prescription(REF, List.of(new PrescriptionLine(REF, "prescribed", "Demo", null, BigDecimal.valueOf(30), null))),
                "Patient/demo", json.createObjectNode().put("text", "Demo"), null));
        return new Confirm(UUID.fromString("40a97a7a-482b-4d83-89a4-2bb2cd69305c"),
                service.identify(jwt, null, new Identify("DEMO1")).contextId(),
                REF, List.of(new SelectedLine(REF, quantity, medicationId, 30, expected)));
    }
}
