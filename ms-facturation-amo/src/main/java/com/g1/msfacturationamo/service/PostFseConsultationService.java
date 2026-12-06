package com.g1.msfacturationamo.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.g1.msfacturationamo.entity.FseConsultation;
import com.g1.msfacturationamo.integration.ConsentCheckPort;
import com.g1.msfacturationamo.integration.FseValidatedEventPublisher;
import com.g1.msfacturationamo.integration.IdentityInsClient;
import com.g1.msfacturationamo.integration.LiquidationPort;
import com.g1.msfacturationamo.integration.StubLiquidationPort;
import com.g1.msfacturationamo.repository.FseConsultationRepository;
import com.g1.msfacturationamo.web.ApiException;
import com.g1.msfacturationamo.web.dto.ConsultationFseRequest;
import com.g1.msfacturationamo.web.dto.ConsultationFseResponse;
import com.g1.msfacturationamo.web.dto.FseValidatedEvent;
import com.g1.msfacturationamo.web.dto.InsEligibility;
import com.g1.msfacturationamo.web.dto.LiquidationCommand;
import com.g1.msfacturationamo.web.dto.LiquidationResult;
import org.slf4j.MDC;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.List;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Optional;

@Service
public class PostFseConsultationService {

    private static final String SOURCE_SYSTEM = "DPI_CONSULTATION";

    private final FseConsultationRepository repository;
    private final IdentityInsClient identityInsClient;
    private final Optional<ConsentCheckPort> consentCheckPort;
    private final LiquidationPort liquidationPort;
    private final FseValidatedEventPublisher eventPublisher;
    private final ObjectMapper objectMapper;
    private final TransactionTemplate transactionTemplate;

    public PostFseConsultationService(
            FseConsultationRepository repository,
            IdentityInsClient identityInsClient,
            Optional<ConsentCheckPort> consentCheckPort,
            LiquidationPort liquidationPort,
            FseValidatedEventPublisher eventPublisher,
            ObjectMapper objectMapper,
            TransactionTemplate transactionTemplate) {
        this.repository = repository;
        this.identityInsClient = identityInsClient;
        this.consentCheckPort = consentCheckPort;
        this.liquidationPort = liquidationPort;
        this.eventPublisher = eventPublisher;
        this.objectMapper = objectMapper;
        this.transactionTemplate = transactionTemplate;
    }

    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public ConsultationFseResponse submit(ConsultationFseRequest request, String idempotencyKey) {
        String key = idempotencyKey == null || idempotencyKey.isBlank() ? request.consultationId() : idempotencyKey;
        String correlationId = MDC.get("correlationId");
        if (key.length() > 128 || (correlationId != null && correlationId.length() > 64)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, ExceptionCodes.VALIDATION_ERROR,
                    "En-tête d’idempotence ou de corrélation trop long.");
        }

        ConsultationFseRequest normalized = new ConsultationFseRequest(
                request.consultationId(), request.fseId(), request.ins().trim().toUpperCase(Locale.ROOT),
                request.encounterId(), request.dateConsultation(), request.codeNgap().trim().toUpperCase(Locale.ROOT),
                request.montantFacture().setScale(2), request.establishmentCode(), request.organismeAmo(),
                request.inpePraticien());
        String hash = canonicalHash(normalized);
        Optional<FseConsultation> previous = repository.findBySourceSystemAndIdempotencyKey(SOURCE_SYSTEM, key);
        if (previous.isPresent()) {
            return replay(previous.get(), hash);
        }

        boolean stub = liquidationPort instanceof StubLiquidationPort;
        FseConsultation stored;
        try {
            stored = repository.saveAndFlush(newEntity(normalized, key, hash, correlationId, stub));
        } catch (DataIntegrityViolationException exception) {
            // La transaction d’insertion a été annulée avant la lecture du gagnant.
            return repository.findBySourceSystemAndIdempotencyKey(SOURCE_SYSTEM, key)
                    .map(row -> replay(row, hash))
                    .orElseThrow(PostFseConsultationService::conflict);
        }

        try {
            InsEligibility eligibility = verifyEligibility(stored.getIns());
            LiquidationResult liquidation = liquidate(stored, eligibility);
            return transactionTemplate.execute(tx -> finalizeConsultation(stored.getId(), liquidation, stub));
        } catch (ApiException exception) {
            reject(stored.getId(), exception.getCode());
            throw exception;
        } catch (RuntimeException exception) {
            reject(stored.getId(), ExceptionCodes.ERREUR_INTERNE);
            throw exception;
        }
    }

    private InsEligibility verifyEligibility(String ins) {
        InsEligibility eligibility = identityInsClient.verify(ins);
        if (eligibility == null || !eligibility.droitsOuverts()) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, ExceptionCodes.DROITS_FERMES, "Droits AMO fermés.");
        }
        if (consentCheckPort.isPresent() && !consentCheckPort.get().careAllowed(ins)) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, ExceptionCodes.CONSENTEMENT_REFUSE, "Consentement refusé.");
        }
        return eligibility;
    }

    private LiquidationResult liquidate(FseConsultation row, InsEligibility eligibility) {
        String organisme = row.getOrganismeAmo();
        if (organisme == null || organisme.isBlank()) {
            organisme = eligibility.organismeAmo();
        }
        try {
            LiquidationResult result = liquidationPort.liquidate(new LiquidationCommand(
                    row.getIns(), eligibility.statutAld(), organisme, row.getCodeNgap(),
                    1, row.getMontantFacture(), row.getDateConsultation()));
            if (result == null) {
                throw new IllegalStateException("Résultat de liquidation absent.");
            }
            return result;
        } catch (RuntimeException exception) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, ExceptionCodes.LIQUIDATION_INDISPONIBLE,
                    "Liquidation indisponible.");
        }
    }

    private ConsultationFseResponse finalizeConsultation(Long id, LiquidationResult result, boolean stub) {
        FseConsultation row = repository.findById(id).orElseThrow();
        if (stub) {
            row.setStatutLiquidation("EN_ATTENTE_LIQUIDATION");
        } else {
            row.setStatutFse("VALIDEE");
            row.setStatutLiquidation(result.statutLiquidation());
            row.setLiquidationId(result.liquidationId());
            row.setBaseTnr(result.baseTnr());
            row.setTauxAmoApplique(result.tauxAmoApplique());
            row.setPartAmoRemboursee(result.partAmoRembourse());
            row.setResteACharge(result.resteACharge());
            eventPublisher.publish(new FseValidatedEvent(
                    row.getFseId(), row.getIns(), row.getConsultationId(), row.getCorrelationId(),
                    row.getInpePraticien(), row.getDateConsultation(), row.getMontantFacture(), "CONSULTATION",
                    result.baseTnr(), row.getCodeNgap(), List.of(row.getCodeNgap()),
                    result.partAmoRembourse()));
        }
        return toResponse(row, false);
    }

    private void reject(Long id, String errorCode) {
        transactionTemplate.executeWithoutResult(tx -> {
            FseConsultation row = repository.findById(id).orElseThrow();
            row.setStatutFse("REJETEE");
            row.setErrorCode(errorCode);
        });
    }

    private static FseConsultation newEntity(
            ConsultationFseRequest request, String key, String hash, String correlationId, boolean stub) {
        FseConsultation row = new FseConsultation();
        row.setFseId(request.fseId());
        row.setConsultationId(request.consultationId());
        row.setIdempotencyKey(key);
        row.setPayloadHash(hash);
        row.setSourceSystem(SOURCE_SYSTEM);
        row.setIns(request.ins());
        row.setEncounterId(request.encounterId());
        row.setDateConsultation(request.dateConsultation());
        row.setCodeNgap(request.codeNgap());
        row.setMontantFacture(request.montantFacture());
        row.setEstablishmentCode(request.establishmentCode());
        row.setOrganismeAmo(request.organismeAmo());
        row.setInpePraticien(request.inpePraticien());
        row.setStatutFse("RECUE");
        row.setMode(stub ? "STUB" : "REAL");
        row.setCorrelationId(correlationId);
        return row;
    }

    private static ConsultationFseResponse replay(FseConsultation row, String hash) {
        if (!hash.equals(row.getPayloadHash())) {
            throw conflict();
        }
        return toResponse(row, true);
    }

    private static ApiException conflict() {
        return new ApiException(HttpStatus.CONFLICT, ExceptionCodes.CONFLIT_IDEMPOTENCE,
                "Clé d’idempotence ou identifiant FSE déjà utilisé.");
    }

    private static ConsultationFseResponse toResponse(FseConsultation row, boolean replayed) {
        return new ConsultationFseResponse(
                row.getFseId(), row.getConsultationId(), row.getIns(), row.getEncounterId(), row.getInpePraticien(),
                row.getDateConsultation(), row.getCodeNgap(), row.getMontantFacture(), row.getStatutFse(),
                row.getStatutLiquidation(), row.getLiquidationId(), row.getBaseTnr(), row.getTauxAmoApplique(),
                row.getPartAmoRemboursee(), row.getResteACharge(), replayed);
    }

    private String canonicalHash(ConsultationFseRequest request) {
        try {
            byte[] bytes = objectMapper.writeValueAsBytes(request);
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (JsonProcessingException | NoSuchAlgorithmException exception) {
            throw new IllegalStateException("Impossible de calculer l’empreinte de la FSE.", exception);
        }
    }
}
