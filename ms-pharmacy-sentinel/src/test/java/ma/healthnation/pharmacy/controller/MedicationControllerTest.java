package ma.healthnation.pharmacy.controller;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import jakarta.validation.Validation;
import ma.healthnation.pharmacy.dto.MedicationRequest;
import ma.healthnation.pharmacy.entity.MedicationEntity;
import ma.healthnation.pharmacy.repository.MedicationRepository;
import ma.healthnation.pharmacy.service.MedicationService;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class MedicationControllerTest {
    private static final String SYSTEM = "urn:pharmacy:demo";
    private static final String CODE = "MED-DEMO-01";
    private final MedicationRepository repository = mock();
    private final MedicationService service = new MedicationService(repository);
    private final MedicationController controller = new MedicationController(service, mock(), mock());
    private final MedicationEntity item = new MedicationEntity(UUID.randomUUID(), SYSTEM, CODE,
            "Principe fictif", "Produit fictif", "Dosage fictif", "Comprimé", null,
            "Boîte", "Démo", false, false, null, null);

    @Test
    void pharmacistCanReadPrescriptionFlagAndInactiveStatusByExactReference() {
        when(repository.findByReference(SYSTEM, CODE)).thenReturn(java.util.Optional.of(item));
        var result = controller.reference(jwt("PHARMACIEN"), SYSTEM, CODE);
        assertFalse(result.ordonnanceRequise());
        assertFalse(result.active());
        assertEquals(SYSTEM, result.system());
        assertEquals(CODE, result.code());
    }

    @Test
    void pharmacistCannotChangeCatalogue() {
        var error = assertThrows(ResponseStatusException.class,
                () -> controller.deactivate(jwt("PHARMACIEN"), item.id()));
        assertEquals(HttpStatus.FORBIDDEN, error.getStatusCode());
        verifyNoInteractions(repository);
    }

    @Test
    void updateRejectsChangingStableReference() {
        when(repository.find(item.id())).thenReturn(java.util.Optional.of(item));
        var request = new MedicationRequest(SYSTEM, "OTHER", "Principe", "Produit", "Dosage",
                "Forme", null, "Boîte", "Démo", true, null, null);
        var error = assertThrows(ResponseStatusException.class, () -> service.update(item.id(), request));
        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        verify(repository, never()).update(any());
    }

    private Jwt jwt(String role) {
        return Jwt.withTokenValue("fixture").header("alg", "RS256").claim("roles", List.of(role)).build();
    }

    @Test
    void billingIsOptionalButMustBeCompleteAndRepresentableInMad() {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var validator = factory.getValidator();
            assertTrue(validator.validate(product(null, null)).isEmpty());
            assertTrue(validator.validate(product("G1-123", "0.00")).isEmpty());
            assertTrue(validator.validate(product("G1-123", "12.50")).isEmpty());
            assertFalse(validator.validate(product("  ", "12.50")).isEmpty());
            assertFalse(validator.validate(product("G1-123", null)).isEmpty());
            assertFalse(validator.validate(product("G1-123", "-1")).isEmpty());
            assertFalse(validator.validate(product("G1-123", "1.999")).isEmpty());
            assertFalse(validator.validate(product("G1-123", "10000000000")).isEmpty());
            assertFalse(validator.validate(product("X".repeat(33), "1")).isEmpty());
        }
    }

    private MedicationRequest product(String code, String price) {
        return new MedicationRequest(SYSTEM, CODE, "Principe", "Produit", "Dosage",
                "Forme", "C08CA01", "Boîte", "Démo", true, code, price == null ? null : new BigDecimal(price));
    }
}
