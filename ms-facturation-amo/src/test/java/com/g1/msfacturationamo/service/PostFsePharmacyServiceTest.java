package com.g1.msfacturationamo.service;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.g1.msfacturationamo.entity.FsePharmacy;
import com.g1.msfacturationamo.integration.ConsentCheckPort;
import com.g1.msfacturationamo.integration.FraudCheckPort;
import com.g1.msfacturationamo.integration.FseValidatedEventPublisher;
import com.g1.msfacturationamo.integration.IdentityInsClient;
import com.g1.msfacturationamo.integration.LiquidationPort;
import com.g1.msfacturationamo.integration.PrescriptionVerificationPort;
import com.g1.msfacturationamo.integration.StubLiquidationPort;
import com.g1.msfacturationamo.repository.FsePharmacyRepository;
import com.g1.msfacturationamo.web.ApiException;
import com.g1.msfacturationamo.web.dto.FraudCheckCommand;
import com.g1.msfacturationamo.web.dto.FraudDecision;
import com.g1.msfacturationamo.web.dto.FseValidatedEvent;
import com.g1.msfacturationamo.web.dto.InsEligibility;
import com.g1.msfacturationamo.web.dto.LiquidationCommand;
import com.g1.msfacturationamo.web.dto.LiquidationResult;
import com.g1.msfacturationamo.web.dto.PharmacyDispensationRequest;
import com.g1.msfacturationamo.web.dto.PharmacyFseResponse;
import com.g1.msfacturationamo.web.dto.PrescriptionVerification;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Answers;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.security.MessageDigest;
import java.time.LocalDate;
import java.util.HexFormat;
import java.util.Optional;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** Pure unit tests: no Spring context, no database, no Docker, no real HTTP calls. */
@ExtendWith(MockitoExtension.class)
class PostFsePharmacyServiceTest {

    private static final String KEY = "IDEM-1";
    private static final String INS = "ins-ma-2026-77120345";

    @Mock
    private FsePharmacyRepository repository;
    @Mock
    private FsePharmacyStore store;
    @Mock
    private IdentityInsClient identityInsClient;
    @Mock
    private PrescriptionVerificationPort prescriptionVerificationPort;
    @Mock
    private ConsentCheckPort consentCheckPort;
    @Mock
    private FraudCheckPort fraudCheckPort;
    @Mock
    private LiquidationPort liquidationPort;
    @Mock
    private FseValidatedEventPublisher eventPublisher;

    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());

    /** Utility class has a private constructor; real methods are used without instantiating it. */
    @Mock(answer = Answers.CALLS_REAL_METHODS)
    private FsePharmacyMapper mapper;

    private PharmacyDispensationRequest request;
    private FsePharmacy entity;
    private PostFsePharmacyService service;

    @BeforeEach
    void setUp() {
        request = validRequest();
        service = new ServiceBuilder().build();
        lenient().when(repository.findBySourceSystemAndIdempotencyKey(anyString(), anyString()))
                .thenReturn(Optional.empty());
        lenient().when(store.create(any())).thenAnswer(invocation -> {
            entity = invocation.getArgument(0);
            entity.setId(1L);
            return entity;
        });
        lenient().when(repository.findById(1L)).thenAnswer(invocation -> Optional.of(entity));
        lenient().doAnswer(invocation -> {
            entity.setStatutFse("REJETEE");
            entity.setErrorCode(invocation.getArgument(1));
            return null;
        }).when(store).reject(anyLong(), anyString());
        lenient().doAnswer(invocation -> {
            entity.setStatutFse(invocation.getArgument(1));
            entity.setStatutLiquidation(invocation.getArgument(2));
            entity.setBaseTnr(invocation.getArgument(3));
            entity.setTauxAmoApplique(invocation.getArgument(4));
            entity.setPartAmoRembourse(invocation.getArgument(5));
            entity.setResteACharge(invocation.getArgument(6));
            entity.setLiquidationId(invocation.getArgument(7));
            return null;
        }).when(store).finalizeOk(anyLong(), any(), any(), any(), any(), any(), any(), any());
        lenient().when(identityInsClient.verify(anyString())).thenReturn(eligible());
        lenient().when(prescriptionVerificationPort.verify(anyString()))
                .thenReturn(new PrescriptionVerification(true, null));
        lenient().when(consentCheckPort.careAllowed(anyString())).thenReturn(true);
        lenient().when(fraudCheckPort.check(any()))
                .thenReturn(new FraudDecision("ACCEPTE", null));
    }

    @AfterEach
    void tearDown() {
        MDC.clear();
    }

    @Test
    void idempotentReplayWithSameHashMakesNoExternalCallsAndNoWrites() throws Exception {
        String hash = payloadHash(request);
        FsePharmacy row = mapper.newEntity(request, KEY, hash, "REAL", "corr-old");
        row.setId(7L);
        row.setStatutFse("VALIDEE");
        row.setStatutLiquidation("LIQUIDEE");
        when(repository.findBySourceSystemAndIdempotencyKey("PHARMACY_SENTINEL", KEY))
                .thenReturn(Optional.of(row));

        PharmacyFseResponse response = service.submit(request, KEY);

        assertThat(response.idempotent()).isTrue();
        assertThat(response.fseId()).isEqualTo(request.fseId());
        assertThat(response.statutFse()).isEqualTo("VALIDEE");
        verifyNoInteractions(identityInsClient, prescriptionVerificationPort, consentCheckPort,
                fraudCheckPort, liquidationPort, eventPublisher, store);
    }

    @Test
    void replayWithDifferentHashIsConflict() throws Exception {
        FsePharmacy row = mapper.newEntity(request, KEY, "0".repeat(64), "REAL", "corr-old");
        row.setId(7L);
        when(repository.findBySourceSystemAndIdempotencyKey("PHARMACY_SENTINEL", KEY))
                .thenReturn(Optional.of(row));

        assertThatThrownBy(() -> service.submit(request, KEY))
                .isInstanceOfSatisfying(ApiException.class, error -> {
                    assertThat(error.getStatus()).isEqualTo(HttpStatus.CONFLICT);
                    assertThat(error.getCode()).isEqualTo(ExceptionCodes.CONFLIT_IDEMPOTENCE);
                });
        verifyNoInteractions(identityInsClient, prescriptionVerificationPort, consentCheckPort,
                fraudCheckPort, liquidationPort, eventPublisher, store);
    }

    @ParameterizedTest
    @MethodSource("identityFailures")
    void identityErrorsArePreservedAndRejected(HttpStatus status, String code) {
        ApiException upstream = new ApiException(status, code, "upstream");
        when(identityInsClient.verify(anyString())).thenThrow(upstream);

        assertThatThrownBy(() -> service.submit(request, KEY)).isSameAs(upstream);

        verify(store).reject(1L, code);
        verifyNoInteractions(liquidationPort, eventPublisher);
    }

    private static Stream<Arguments> identityFailures() {
        return Stream.of(
                Arguments.of(HttpStatus.NOT_FOUND, ExceptionCodes.INS_INCONNU),
                Arguments.of(HttpStatus.SERVICE_UNAVAILABLE, ExceptionCodes.INS_SERVICE_INDISPONIBLE),
                Arguments.of(HttpStatus.GATEWAY_TIMEOUT, ExceptionCodes.INS_SERVICE_TIMEOUT));
    }

    @Test
    void closedRightsAreRejectedWith422() {
        when(identityInsClient.verify(anyString()))
                .thenReturn(new InsEligibility(INS.toUpperCase(), "VALIDEE", false, "CNOPS", false));

        assertThatThrownBy(() -> service.submit(request, KEY))
                .isInstanceOfSatisfying(ApiException.class, error -> {
                    assertThat(error.getStatus()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
                    assertThat(error.getCode()).isEqualTo(ExceptionCodes.DROITS_FERMES);
                });

        verify(store).reject(1L, ExceptionCodes.DROITS_FERMES);
        verifyNoInteractions(liquidationPort, eventPublisher);
    }

    @Test
    void invalidPrescriptionIsRejectedWith422() {
        when(prescriptionVerificationPort.verify(anyString()))
                .thenReturn(new PrescriptionVerification(false, "format"));

        assertThatThrownBy(() -> service.submit(request, KEY))
                .isInstanceOfSatisfying(ApiException.class, error -> {
                    assertThat(error.getStatus()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
                    assertThat(error.getCode()).isEqualTo(ExceptionCodes.PRESCRIPTION_INVALIDE);
                });

        verify(store).reject(1L, ExceptionCodes.PRESCRIPTION_INVALIDE);
        verifyNoInteractions(liquidationPort, eventPublisher);
    }

    @Test
    void refusedConsentIsRejectedWith422() {
        when(consentCheckPort.careAllowed(anyString())).thenReturn(false);

        assertThatThrownBy(() -> service.submit(request, KEY))
                .isInstanceOfSatisfying(ApiException.class, error -> {
                    assertThat(error.getStatus()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
                    assertThat(error.getCode()).isEqualTo(ExceptionCodes.CONSENTEMENT_REFUSE);
                });

        verify(store).reject(1L, ExceptionCodes.CONSENTEMENT_REFUSE);
        verifyNoInteractions(liquidationPort, eventPublisher);
    }

    @Test
    void rejectedFraudIsRejectedWith422WithoutLiquidation() {
        when(fraudCheckPort.check(any())).thenReturn(new FraudDecision("REJETE", "score"));

        assertThatThrownBy(() -> service.submit(request, KEY))
                .isInstanceOfSatisfying(ApiException.class, error -> {
                    assertThat(error.getStatus()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
                    assertThat(error.getCode()).isEqualTo(ExceptionCodes.FRAUDE_REJETEE);
                });

        verify(store).reject(1L, ExceptionCodes.FRAUDE_REJETEE);
        verifyNoInteractions(liquidationPort, eventPublisher);
    }

    @Test
    void liquidationFailureBecomes503AndRejects() {
        when(liquidationPort.liquidate(any())).thenThrow(new IllegalStateException("downstream"));

        assertThatThrownBy(() -> service.submit(request, KEY))
                .isInstanceOfSatisfying(ApiException.class, error -> {
                    assertThat(error.getStatus()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
                    assertThat(error.getCode()).isEqualTo(ExceptionCodes.LIQUIDATION_INDISPONIBLE);
                });

        verify(store).reject(1L, ExceptionCodes.LIQUIDATION_INDISPONIBLE);
        verifyNoInteractions(eventPublisher);
    }

    @Test
    void stubModeKeepsRecueWithoutAmountsOrEvent() {
        service = new ServiceBuilder().withLiquidationPort(new StubLiquidationPort()).build();

        PharmacyFseResponse response = service.submit(request, KEY);

        assertThat(response.mode()).isEqualTo("STUB");
        assertThat(response.idempotent()).isFalse();
        assertThat(response.statutFse()).isEqualTo("RECUE");
        assertThat(response.statutLiquidation()).isEqualTo("EN_ATTENTE_LIQUIDATION");
        assertThat(response.baseTnr()).isNull();
        assertThat(response.tauxAmoApplique()).isNull();
        assertThat(response.partAmoRembourse()).isNull();
        assertThat(response.resteACharge()).isNull();
        assertThat(entity.getLiquidationId()).isNull();
        verify(store).finalizeOk(eq(1L), eq("RECUE"), eq("EN_ATTENTE_LIQUIDATION"),
                eq(null), eq(null), eq(null), eq(null), eq(null));
        verifyNoInteractions(eventPublisher);
    }

    @Test
    void realModeValidatesCopiesAmountsAndPublishesEventWithoutSynchronousFraudPort() {
        service = new ServiceBuilder().withoutFraudCheck().build();
        LiquidationResult result = new LiquidationResult(
                "LIQUIDEE",
                new BigDecimal("20.00"),
                new BigDecimal("1.0000"),
                new BigDecimal("20.00"),
                new BigDecimal("4.50"),
                "LIQ-99", "PHARM-300");
        when(liquidationPort.liquidate(any())).thenReturn(result);

        PharmacyFseResponse response = service.submit(request, KEY);

        assertThat(response.mode()).isEqualTo("REAL");
        assertThat(response.statutFse()).isEqualTo("VALIDEE");
        assertThat(response.statutLiquidation()).isEqualTo("LIQUIDEE");
        assertThat(response.baseTnr()).isEqualByComparingTo("20.00");
        assertThat(response.tauxAmoApplique()).isEqualByComparingTo("1.0000");
        assertThat(response.partAmoRembourse()).isEqualByComparingTo("20.00");
        assertThat(response.resteACharge()).isEqualByComparingTo("4.50");
        assertThat(entity.getLiquidationId()).isEqualTo("LIQ-99");
        ArgumentCaptor<FseValidatedEvent> event = ArgumentCaptor.forClass(FseValidatedEvent.class);
        verify(eventPublisher).publish(event.capture());
        assertThat(event.getValue().fseId()).isEqualTo(request.fseId());
        assertThat(event.getValue().dispensationId()).isEqualTo(request.dispensationId());
        assertThat(event.getValue().inpe()).isEqualTo(request.inpePharmacien());
        assertThat(event.getValue().dateSoins()).isEqualTo(request.dateDispensation());
        assertThat(event.getValue().montantTotal()).isEqualByComparingTo(request.montantFacture());
        assertThat(event.getValue().typeFse()).isEqualTo("PHARMACY");
        assertThat(event.getValue().baseTnr()).isEqualByComparingTo("20.00");
        assertThat(event.getValue().codeNgap()).isEqualTo("PHARM-300");
        assertThat(event.getValue().actesNgap()).containsExactly("PHARM-300");
        assertThat(event.getValue().partAmoRemboursee()).isEqualByComparingTo("20.00");
        verify(prescriptionVerificationPort).verify(request.prescriptionReference());
    }

    @Test
    void liquidationCommandUsesNormalizedInsChosenOrganismAndRequestData() {
        when(liquidationPort.liquidate(any())).thenReturn(realResult());

        service.submit(request, KEY);

        ArgumentCaptor<LiquidationCommand> command = ArgumentCaptor.forClass(LiquidationCommand.class);
        verify(liquidationPort).liquidate(command.capture());
        assertThat(command.getValue().ins()).isEqualTo(INS.toUpperCase(java.util.Locale.ROOT));
        assertThat(command.getValue().organismeAmo()).isEqualTo("CNOPS");

        assertThat(command.getValue().statutAld()).isTrue();
        assertThat(command.getValue().dateDispensation()).isEqualTo(LocalDate.of(2026, 11, 28));
        assertThat(command.getValue().quantite()).isEqualTo(2);
        assertThat(command.getValue().montantFacture()).isEqualByComparingTo("24.50");
    }

    @Test
    void blankRequestOrganismFallsBackToIdentityOrganism() {
        PharmacyDispensationRequest withoutOrganism = new PharmacyDispensationRequest(
                request.dispensationId(), request.fseId(), request.ins(),
                request.prescriptionReference(), request.dateDispensation(), request.codeProduit(),
                request.quantite(), request.montantFacture(), request.establishmentCode(),
                "  ", request.inpePharmacien());
        when(liquidationPort.liquidate(any())).thenReturn(realResult());

        service.submit(withoutOrganism, KEY);

        ArgumentCaptor<LiquidationCommand> command = ArgumentCaptor.forClass(LiquidationCommand.class);
        verify(liquidationPort).liquidate(command.capture());
        assertThat(command.getValue().organismeAmo()).isEqualTo("CNSS");
    }

    @Test
    void headerlessRequestFallsBackToDispensationIdAsIdempotencyKey() {
        when(liquidationPort.liquidate(any())).thenReturn(realResult());

        service.submit(request, "   ");

        ArgumentCaptor<FsePharmacy> created = ArgumentCaptor.forClass(FsePharmacy.class);
        verify(store).create(created.capture());
        assertThat(created.getValue().getIdempotencyKey()).isEqualTo(request.dispensationId());
    }

    @Test
    void correlationIdComesFromMdcAndIsPropagatedToResponseAndEvent() {
        MDC.put("correlationId", "corr-abc-123");
        when(liquidationPort.liquidate(any())).thenReturn(realResult());

        PharmacyFseResponse response = service.submit(request, KEY);

        assertThat(response.correlationId()).isEqualTo("corr-abc-123");
        assertThat(entity.getCorrelationId()).isEqualTo("corr-abc-123");
        ArgumentCaptor<FseValidatedEvent> event = ArgumentCaptor.forClass(FseValidatedEvent.class);
        verify(eventPublisher).publish(event.capture());
        assertThat(event.getValue().correlationId()).isEqualTo("corr-abc-123");
    }

    @Test
    void logsNeverContainInsOrOtherSensitiveValues() {
        Logger rootLogger = (Logger) LoggerFactory.getLogger(Logger.ROOT_LOGGER_NAME);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        rootLogger.addAppender(appender);
        String sensitiveIns = "INS-MA-Youssef-AB123456";
        PharmacyDispensationRequest sensitiveRequest = new PharmacyDispensationRequest(
                "DISP-SENSITIVE", "FSE-SENSITIVE", sensitiveIns, "ORD-2026-00999",
                LocalDate.of(2026, 11, 28), "CIP-1", 1, new BigDecimal("1.00"),
                "PHARMACIE_RABAT_014", "CNOPS", "INPE-PH-1");
        when(liquidationPort.liquidate(any())).thenReturn(realResult());
        try {
            service.submit(sensitiveRequest, KEY);
        } finally {
            rootLogger.detachAppender(appender);
            appender.stop();
        }

        String logs = appender.list.stream()
                .map(ILoggingEvent::getFormattedMessage)
                .reduce("", (a, b) -> a + '\n' + b);
        assertThat(logs).doesNotContain(sensitiveIns)
                .doesNotContain(sensitiveIns.toUpperCase(java.util.Locale.ROOT))
                .doesNotContain("Youssef")
                .doesNotContain("AB123456");
    }

    @Test
    void neverCallsLiquidationForRejectedRequest() {
        when(identityInsClient.verify(anyString()))
                .thenReturn(new InsEligibility(INS.toUpperCase(), "VALIDEE", false, "CNOPS", false));

        assertThatThrownBy(() -> service.submit(request, KEY)).isInstanceOf(ApiException.class);

        verify(liquidationPort, never()).liquidate(any());
        verify(store, never()).finalizeOk(anyLong(), any(), any(), any(), any(), any(), any(), any());
    }

    private LiquidationResult realResult() {
        return new LiquidationResult("LIQUIDEE", new BigDecimal("20.00"), new BigDecimal("1.0000"),
                new BigDecimal("20.00"), new BigDecimal("4.50"), "LIQ-99");
    }

    private static InsEligibility eligible() {
        return new InsEligibility(INS.toUpperCase(java.util.Locale.ROOT), "QUALIFIEE", true, "CNSS", true);
    }

    private static PharmacyDispensationRequest validRequest() {
        return new PharmacyDispensationRequest(
                "DISP-2026-00417",
                "FSE-PH-2026-00417",
                INS,
                "ORD-2026-00318",
                LocalDate.of(2026, 11, 28),
                "CIP-3400930123456",
                2,
                new BigDecimal("24.50"),
                "PHARMACIE_RABAT_014",
                "CNOPS",
                "INPE-PH-00881");
    }

    private String payloadHash(PharmacyDispensationRequest source) throws Exception {
        ObjectMapper canonical = objectMapper.copy()
                .enable(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS)
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        PharmacyDispensationRequest normalized = new PharmacyDispensationRequest(
                source.dispensationId(), source.fseId(),
                source.ins().trim().toUpperCase(java.util.Locale.ROOT),
                source.prescriptionReference(), source.dateDispensation(), source.codeProduit(),
                source.quantite(), source.montantFacture(), source.establishmentCode(),
                source.organismeAmo(), source.inpePharmacien());
        byte[] digest = MessageDigest.getInstance("SHA-256")
                .digest(canonical.writeValueAsBytes(normalized));
        return HexFormat.of().formatHex(digest);
    }

    /** Builds the service with either the mocked REAL port or the safe STUB port. */
    private final class ServiceBuilder {
        private LiquidationPort port = liquidationPort;
        private FraudCheckPort fraudPort = fraudCheckPort;

        private ServiceBuilder withoutFraudCheck() {
            fraudPort = null;
            return this;
        }

        private ServiceBuilder withLiquidationPort(LiquidationPort replacement) {
            this.port = replacement;
            return this;
        }

        private PostFsePharmacyService build() {
            // Unit tests have no real PlatformTransactionManager. We supply a
            // TransactionTemplate that simply executes the callback inline so that
            // the existing service logic runs without a full Spring context.
            TransactionTemplate noOpTx = new TransactionTemplate() {
                @Override
                public <T> T execute(TransactionCallback<T> action) {
                    return action.doInTransaction(null);
                }
            };
            return new PostFsePharmacyService(
                    repository, store, identityInsClient, prescriptionVerificationPort,
                    Optional.of(consentCheckPort), fraudPort, port, eventPublisher,
                    mapper, objectMapper, "PHARMACY_SENTINEL", noOpTx);
        }
    }
}
