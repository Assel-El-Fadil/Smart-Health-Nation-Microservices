package com.g1.msfacturationamo.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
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
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.lang.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.List;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * Orchestrates POST /api/v1/fse/pharmacy. All external calls happen outside JDBC transactions;
 * every state write goes through {@link FsePharmacyStore} in its own short transaction.
 * No request value (INS, names, identifiers, amounts) is ever logged.
 */
@Service
public class PostFsePharmacyService {

    private static final String CORRELATION_MDC_KEY = "correlationId";
    private static final String MODE_STUB = "STUB";
    private static final String MODE_REAL = "REAL";
    private static final String STATUT_RECUE = "RECUE";
    private static final String STATUT_VALIDEE = "VALIDEE";
    private static final String STATUT_EN_ATTENTE = "EN_ATTENTE_LIQUIDATION";
    private static final String FRAUDE_REJETE = "REJETE";

    private final FsePharmacyRepository repository;
    private final FsePharmacyStore store;
    private final IdentityInsClient identityInsClient;
    private final PrescriptionVerificationPort prescriptionVerificationPort;
    private final Optional<ConsentCheckPort> consentCheckPort;
    private final FraudCheckPort fraudCheckPort;
    private final LiquidationPort liquidationPort;
    private final FseValidatedEventPublisher eventPublisher;
    private final FsePharmacyMapper mapper;
    private final ObjectMapper objectMapper;
    private final String sourceSystem;
    /** Used to run finalizeOk + outbox insert in one atomic transaction. */
    private final TransactionTemplate transactionTemplate;

    public PostFsePharmacyService(
            FsePharmacyRepository repository,
            FsePharmacyStore store,
            IdentityInsClient identityInsClient,
            @Nullable PrescriptionVerificationPort prescriptionVerificationPort,
            Optional<ConsentCheckPort> consentCheckPort,
            @Nullable FraudCheckPort fraudCheckPort,
            LiquidationPort liquidationPort,
            FseValidatedEventPublisher eventPublisher,
            FsePharmacyMapper mapper,
            ObjectMapper objectMapper,
            @Value("${identity.service.source-system:PHARMACY_SENTINEL}") String sourceSystem,
            TransactionTemplate transactionTemplate) {
        this.repository = repository;
        this.store = store;
        this.identityInsClient = identityInsClient;
        this.prescriptionVerificationPort = prescriptionVerificationPort;
        this.consentCheckPort = consentCheckPort;
        this.fraudCheckPort = fraudCheckPort;
        this.liquidationPort = liquidationPort;
        this.eventPublisher = eventPublisher;
        this.mapper = mapper;
        this.objectMapper = objectMapper;
        this.sourceSystem = sourceSystem;
        this.transactionTemplate = transactionTemplate;
    }

    public PharmacyFseResponse submit(PharmacyDispensationRequest request, String idempotencyKey) {
        return submit(request, idempotencyKey, null);
    }

    public record DispensationVerification(InsEligibility eligibility, PrescriptionVerification prescription) {
    }

    public PharmacyFseResponse submitFromKafka(PharmacyDispensationRequest request,
                                               Supplier<DispensationVerification> verification) {
        // Une seule transaction : en cas d’échec, le rejeu Kafka peut reprendre sans retrouver une FSE partielle.
        return transactionTemplate.execute(tx -> submit(request, request.dispensationId(), verification));
    }

    private PharmacyFseResponse submit(PharmacyDispensationRequest request, String idempotencyKey,
                                       Supplier<DispensationVerification> kafkaVerification) {
        String ins = normalizeIns(request);
        String key = idempotencyKey != null && !idempotencyKey.isBlank()
                ? idempotencyKey
                : request.dispensationId();
        String payloadHash = canonicalHash(request, ins);

        Optional<FsePharmacy> existing = repository.findBySourceSystemAndIdempotencyKey(sourceSystem, key);
        if (existing.isPresent()) {
            return replay(existing.get(), payloadHash);
        }
        if (kafkaVerification == null && prescriptionVerificationPort == null) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "PHARMACIE_INDISPONIBLE",
                    "La vérification de l’ordonnance est indisponible.");
        }

        String mode = liquidationPort instanceof StubLiquidationPort ? MODE_STUB : MODE_REAL;
        String correlationId = correlationId();
        FsePharmacy stored = store.create(mapper.newEntity(request, key, payloadHash, mode, correlationId));
        if (!payloadHash.equals(stored.getPayloadHash())) {
            // Lost the insert race against a request with a different body.
            throw conflict();
        }

        Long id = stored.getId();
        var fromKafka = kafkaVerification == null ? null : kafkaVerification.get();
        InsEligibility eligibility;
        try {
            eligibility = fromKafka == null ? identityInsClient.verify(ins) : fromKafka.eligibility();
        } catch (ApiException e) {
            store.reject(id, e.getCode());
            throw e;
        }

        if (eligibility == null || !eligibility.droitsOuverts()) {
            store.reject(id, ExceptionCodes.DROITS_FERMES);
            throw unprocessable(ExceptionCodes.DROITS_FERMES, "Droits AMO fermés.");
        }

        PrescriptionVerification prescription = fromKafka == null
                ? prescriptionVerificationPort.verify(request.prescriptionReference()) : fromKafka.prescription();
        if (prescription == null || !prescription.valid()) {
            store.reject(id, ExceptionCodes.PRESCRIPTION_INVALIDE);
            throw unprocessable(ExceptionCodes.PRESCRIPTION_INVALIDE, "Prescription invalide.");
        }

        if (consentCheckPort.isPresent() && !consentCheckPort.get().careAllowed(ins)) {
            store.reject(id, ExceptionCodes.CONSENTEMENT_REFUSE);
            throw unprocessable(ExceptionCodes.CONSENTEMENT_REFUSE, "Consentement refusé.");
        }

        if (fraudCheckPort != null) {
            FraudDecision fraud = fraudCheckPort.check(new FraudCheckCommand(
                    ins, request.codeProduit(), request.montantFacture(), request.inpePharmacien()));
            if (fraud != null && FRAUDE_REJETE.equalsIgnoreCase(fraud.decision())) {
                store.reject(id, ExceptionCodes.FRAUDE_REJETEE);
                throw unprocessable(ExceptionCodes.FRAUDE_REJETEE, "Fraude rejetée.");
            }
        }

        LiquidationResult liquidation = liquidate(request, ins, eligibility, id);
        finalize(stored, id, mode, liquidation, ins, correlationId);
        FsePharmacy updated = repository.findById(id).orElse(stored);
        return mapper.toResponse(updated, false);
    }

    private PharmacyFseResponse replay(FsePharmacy row, String payloadHash) {
        if (!payloadHash.equals(row.getPayloadHash())) {
            throw conflict();
        }
        return mapper.toResponse(row, true);
    }

    private LiquidationResult liquidate(
            PharmacyDispensationRequest request,
            String ins,
            InsEligibility eligibility,
            Long id) {
        String organisme = request.organismeAmo() != null && !request.organismeAmo().isBlank()
                ? request.organismeAmo()
                : eligibility.organismeAmo();
        try {
            LiquidationResult result = liquidationPort.liquidate(new LiquidationCommand(
                    ins,
                    eligibility.statutAld(),
                    organisme,
                    request.codeProduit(),
                    request.quantite(),
                    request.montantFacture(),
                    request.dateDispensation()));
            if (result == null) {
                throw new IllegalStateException("liquidation result missing");
            }
            return result;
        } catch (RuntimeException e) {
            store.reject(id, ExceptionCodes.LIQUIDATION_INDISPONIBLE);
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE,
                    ExceptionCodes.LIQUIDATION_INDISPONIBLE, "Liquidation indisponible.");
        }
    }

    private void finalize(
            FsePharmacy stored,
            Long id,
            String mode,
            LiquidationResult liquidation,
            String ins,
            String correlationId) {
        if (MODE_STUB.equals(mode)) {
            store.finalizeOk(id, STATUT_RECUE, STATUT_EN_ATTENTE,
                    null, null, null, null, null);
            return;
        }
        // ── Atomic: FSE status update + outbox insert in one transaction ───────
        // transactionTemplate opens a new transaction (or joins an existing one)
        // so that finalizeOk and eventPublisher.publish commit/rollback together.
        transactionTemplate.executeWithoutResult(tx -> {
            store.finalizeOk(
                    id,
                    STATUT_VALIDEE,
                    liquidation.statutLiquidation(),
                    liquidation.baseTnr(),
                    liquidation.tauxAmoApplique(),
                    liquidation.partAmoRembourse(),
                    liquidation.resteACharge(),
                    liquidation.liquidationId());
            eventPublisher.publish(new FseValidatedEvent(
                    stored.getFseId(), ins, stored.getDispensationId(), correlationId,
                    stored.getInpePharmacien(), stored.getDateDispensation(),
                    stored.getMontantFacture(), "PHARMACY", liquidation.baseTnr(), liquidation.codeNgap(),
                    liquidation.codeNgap() == null ? List.of() : List.of(liquidation.codeNgap()),
                    liquidation.partAmoRembourse()));
        });
    }

    private ApiException conflict() {
        return new ApiException(HttpStatus.CONFLICT,
                ExceptionCodes.CONFLIT_IDEMPOTENCE, "Rejeu avec un payload différent");
    }

    private static ApiException unprocessable(String code, String message) {
        return new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, code, message);
    }

    private static String normalizeIns(PharmacyDispensationRequest request) {
        String ins = request.ins();
        return ins == null ? "" : ins.trim().toUpperCase(Locale.ROOT);
    }

    private String canonicalHash(PharmacyDispensationRequest request, String ins) {
        try {
            ObjectMapper canonical = objectMapper.copy()
                    .enable(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS)
                    .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
            PharmacyDispensationRequest normalized = new PharmacyDispensationRequest(
                    request.dispensationId(),
                    request.fseId(),
                    ins,
                    request.prescriptionReference(),
                    request.dateDispensation(),
                    request.codeProduit(),
                    request.quantite(),
                    request.montantFacture(),
                    request.establishmentCode(),
                    request.organismeAmo(),
                    request.inpePharmacien());
            byte[] bytes = canonical.writeValueAsBytes(normalized);
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(bytes);
            return HexFormat.of().formatHex(digest);
        } catch (JsonProcessingException | NoSuchAlgorithmException e) {
            throw new IllegalStateException("Unable to compute the canonical payload hash", e);
        }
    }

    private static String correlationId() {
        String correlationId = MDC.get(CORRELATION_MDC_KEY);
        return correlationId == null ? "" : correlationId;
    }
}
