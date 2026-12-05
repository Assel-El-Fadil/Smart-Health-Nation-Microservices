package ma.smarthealth.g5.portal.exchange;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import ma.smarthealth.g5.portal.client.G4DpiFhirClient;
import ma.smarthealth.g5.portal.patient.EncounterDetail;
import ma.smarthealth.g5.portal.patient.PatientIdentity;
import ma.smarthealth.g5.portal.security.UserContext;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ExchangeRequestService {
    private static final Set<ExchangeRequestStatus> AUTHORIZED_STATUSES =
            Set.of(ExchangeRequestStatus.AUTHORIZED, ExchangeRequestStatus.COMPLETED);
    private static final Set<ExchangeRequestStatus> ACTIVE_STATUSES = Set.of(
            ExchangeRequestStatus.AWAITING_AUTHORIZATION,
            ExchangeRequestStatus.AUTHORIZED);

    private final ExchangeRequestRepository repository;
    private final G4DpiFhirClient g4Client;
    private final AuthorizationProviderClient authorizationProvider;
    private final G4ExchangeDocumentClient documentClient;
    private final List<String> hospitalIds;
    private final List<String> documentCategories;
    private final Duration pendingExpiry;

    public ExchangeRequestService(
            ExchangeRequestRepository repository,
            G4DpiFhirClient g4Client,
            AuthorizationProviderClient authorizationProvider,
            G4ExchangeDocumentClient documentClient,
            @Value("${app.exchange.hospital-ids}") String hospitalIds,
            @Value("${app.exchange.document-categories}") String documentCategories,
            @Value("${app.auth.mode}") String authMode,
            @Value("${app.g4.mode}") String g4Mode,
            @Value("${app.exchange.expiry-hours:72}") long expiryHours) {
        this.repository = repository;
        this.g4Client = g4Client;
        this.authorizationProvider = authorizationProvider;
        this.documentClient = documentClient;
        List<String> configuredHospitalIds = parseOptions(hospitalIds);
        List<String> configuredDocumentCategories = parseOptions(documentCategories);
        this.hospitalIds = "mock".equalsIgnoreCase(authMode) && configuredHospitalIds.isEmpty()
                ? List.of("HOSPITAL-RABAT", "HOSPITAL-CASA") : configuredHospitalIds;
        this.documentCategories = "mock".equalsIgnoreCase(authMode) && configuredDocumentCategories.isEmpty()
                ? List.of("COMPTE_RENDU", "RESULTAT_BIOLOGIE", "IMAGERIE")
                : "fhir".equalsIgnoreCase(g4Mode) && configuredDocumentCategories.isEmpty()
                        ? List.of("lab_report", "imaging", "ordonnance_pdf", "compte_rendu_pdf", "other")
                        : configuredDocumentCategories;
        if (expiryHours < 1 || expiryHours > 87600) {
            throw new IllegalArgumentException("Exchange authorization expiry must be between 1 and 87600 hours");
        }
        this.pendingExpiry = Duration.ofHours(expiryHours);
    }

    public ExchangeOptions getOptions(UserContext user) {
        requireDoctor(user);
        return new ExchangeOptions(
                hospitalIds.stream().filter(id -> !id.equals(user.activeHospitalId())).toList(),
                documentCategories);
    }

    @Transactional
    public ExchangeRequestResponse create(CreateExchangeRequestRequest body, UserContext user) {
        requireDoctor(user);
        requireSourceHospital(body.sourceHospitalId(), user.activeHospitalId());
        if (!documentCategories.contains(body.documentCategory())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported document category");
        }

        PatientIdentity patient = g4Client.getPatientByIns(body.patientIns(), user)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Patient not found in G4"));
        if (!patient.patientReference().equals(body.patientReference())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Patient reference does not match the INS resolved by G4");
        }
        if (body.encounterId() != null) {
            Optional<EncounterDetail> encounter = g4Client.getEncounter(
                    body.encounterId(), body.patientIns(), body.patientReference(), user);
            if (encounter.isEmpty()) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Encounter not found for this patient");
            }
        }
        if (repository.hasDuplicateActiveRequest(
                body, user.userId(), user.professionalId(), user.activeHospitalId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "An active request already exists for this patient, source and document category");
        }

        ExchangeRequest request = repository.insert(
                body, user.userId(), user.professionalId(), user.activeHospitalId(), pendingExpiry);
        repository.addEvent(request.id(), "REQUEST_CREATED", user.userId(),
                "Partage demandé depuis " + request.targetHospitalId());
        AuthorizationProviderClient.AuthorizationDecision decision = authorizationProvider.evaluate(request);
        if (!ACTIVE_STATUSES.contains(decision.status())
                && decision.status() != ExchangeRequestStatus.REJECTED
                && decision.status() != ExchangeRequestStatus.EXPIRED
                && decision.status() != ExchangeRequestStatus.FAILED) {
            throw new IllegalStateException("Authorization provider returned an unsupported status");
        }
        transition(request, decision.status(), "AUTHORIZATION_" + decision.status().name(),
                authorizationEventDetail(decision.status()), null, user.userId());
        return ExchangeRequestResponse.from(load(request.requestReference(), user));
    }

    public List<ExchangeRequestResponse> list(
            ExchangeRequestStatus status,
            String patientIns,
            String sourceHospitalId,
            Instant createdFrom,
            Instant createdTo,
            UserContext user) {
        requireDoctor(user);
        expirePendingRequests();
        if (createdFrom != null && createdTo != null && createdFrom.isAfter(createdTo)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "createdFrom must be earlier than or equal to createdTo");
        }
        return repository.findVisible(user.userId(), user.professionalId(), user.activeHospitalId(), status,
                        patientIns, sourceHospitalId, createdFrom, createdTo)
                .stream().map(ExchangeRequestResponse::from).toList();
    }

    public ExchangeRequestResponse get(String requestId, UserContext user) {
        return ExchangeRequestResponse.from(load(requestId, user));
    }

    public List<ExchangeRequestEvent> getEvents(String requestId, UserContext user) {
        ExchangeRequest request = load(requestId, user);
        return repository.findEvents(request.id());
    }

    @Transactional
    public List<ExchangeDocumentResponse> getDocuments(String requestId, UserContext user) {
        ExchangeRequest request = load(requestId, user);
        requireDocumentListingAllowed(request);
        List<SharedDocument> documents = documentClient.findDocument(request, user);
        if (documents.isEmpty()) {
            return List.of();
        }
        SharedDocument document = documents.stream()
                .filter(item -> matchesRequest(item, request))
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                        "G4 document does not match the approved exchange request"));
        persistDocumentReference(request, document, user);
        return List.of(toDocumentResponse(requestId, document));
    }

    @Transactional
    public SharedDocumentContent openDocument(
            String requestId, String documentId, UserContext user) {
        ExchangeRequest request = load(requestId, user);
        requireDocumentReadAllowed(request);
        SharedDocument document = documentClient.findDocument(request, user).stream()
                .filter(item -> item.documentReference() != null)
                .filter(item -> publicDocumentId(item.documentReference()).equals(documentId))
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Document not found"));
        if (!matchesRequest(document, request)) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "G4 document does not match the approved exchange request");
        }
        SharedDocumentContent content;
        try {
            content = documentClient.readDocument(request,
                    document.storageKey() == null ? document.documentReference() : document.storageKey(), user);
        } catch (ResponseStatusException exception) {
            if (request.status() == ExchangeRequestStatus.AWAITING_AUTHORIZATION
                    && exception.getStatusCode() == HttpStatus.FORBIDDEN) {
                repository.recordG4AccessRejection(request.id(), user.userId(),
                        "G4 a refusé la lecture du document selon les droits du jeton");
            }
            throw exception;
        }
        persistDocumentReference(request, document, user);
        if (request.status() == ExchangeRequestStatus.AWAITING_AUTHORIZATION
                && documentClient.checksAuthorizationOnDocumentRead()) {
            transition(request, ExchangeRequestStatus.AUTHORIZED, "G4_ACCESS_AUTHORIZED",
                    "G4 a autorisé la lecture du document selon les droits du jeton", null, user.userId());
            request = repository.findByReference(request.requestReference()).orElseThrow(
                    () -> new IllegalStateException("Exchange request disappeared after authorization"));
        }
        if (request.status() == ExchangeRequestStatus.AUTHORIZED) {
            transition(request, ExchangeRequestStatus.COMPLETED, "DOCUMENT_ACCESSED",
                    "Document consulté par le médecin demandeur", document.documentReference(), user.userId());
        }
        return content;
    }

    private ExchangeDocumentResponse toDocumentResponse(String requestId, SharedDocument document) {
        return new ExchangeDocumentResponse(
                publicDocumentId(document.documentReference()),
                document.category(),
                document.sourceHospitalId(),
                document.description(),
                document.issuedAt(),
                "/api/v1/exchange/requests/" + requestId + "/documents/"
                        + publicDocumentId(document.documentReference()) + "/content");
    }

    private void persistDocumentReference(
            ExchangeRequest request, SharedDocument document, UserContext user) {
        String storedReference = document.documentReference();
        Optional<String> existing = repository.findDocumentReference(request.id());
        if (existing.isPresent()) {
            if (!existing.orElseThrow().equals(storedReference)) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                        "G4 document reference changed after authorization");
            }
            return;
        }
        if (!repository.recordDocumentReference(request.id(), storedReference)) {
            String savedReference = repository.findDocumentReference(request.id()).orElse(null);
            if (!storedReference.equals(savedReference)) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                        "G4 document reference changed after authorization");
            }
            return;
        }
        repository.addEvent(request.id(), "DOCUMENT_REFERENCE_AVAILABLE",
                user.userId(), "Référence de document G4 associée à la demande");
    }

    private boolean matchesRequest(SharedDocument document, ExchangeRequest request) {
        return document.documentReference() != null
                && document.sourceHospitalId() != null
                && document.category() != null
                && document.sourceHospitalId().equals(request.sourceHospitalId())
                && document.category().equals(request.documentCategory());
    }

    private String publicDocumentId(String reference) {
        return UUID.nameUUIDFromBytes(reference.getBytes(StandardCharsets.UTF_8)).toString();
    }

    private ExchangeRequest load(String requestId, UserContext user) {
        requireDoctor(user);
        expirePendingRequests();
        ExchangeRequest request = repository.findByReference(requestId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Exchange request not found"));
        boolean ownsRequest = request.requestingUserId().equals(user.userId())
                || (request.requestingUserId().equals(user.professionalId())
                    && request.requestingDoctorId().equals(user.professionalId()));
        if (!ownsRequest
                || !request.targetHospitalId().equals(user.activeHospitalId())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Exchange request not found");
        }
        return request;
    }

    private void requireSourceHospital(String sourceHospitalId, String targetHospitalId) {
        if (!hospitalIds.contains(sourceHospitalId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown source hospital");
        }
        if (sourceHospitalId.equals(targetHospitalId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "An exchange request must target a different hospital");
        }
    }

    private void requireAuthorized(ExchangeRequest request) {
        if (!AUTHORIZED_STATUSES.contains(request.status())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Document access is unavailable until sharing is authorized");
        }
    }

    private void requireDoctor(UserContext user) {
        if (!user.roles().contains("MEDECIN")) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Only an authorized physician can use inter-hospital exchange");
        }
        if (user.professionalId() == null || user.professionalId().isBlank()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "A verified professional identifier is required for exchange requests");
        }
        if (user.professionalId().length() > 64) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "The professional identifier exceeds the supported length");
        }
        if (user.activeHospitalId() == null || user.activeHospitalId().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Select an authorized active hospital");
        }
        if (user.userId() == null || user.userId().isBlank() || user.userId().length() > 100) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "A verified G1 uid is required for exchange requests");
        }
    }

    private void requireDocumentListingAllowed(ExchangeRequest request) {
        if (AUTHORIZED_STATUSES.contains(request.status())) {
            return;
        }
        if (request.status() == ExchangeRequestStatus.AWAITING_AUTHORIZATION
                && documentClient.checksAuthorizationOnDocumentRead()) {
            return;
        }
        requireAuthorized(request);
    }

    private void requireDocumentReadAllowed(ExchangeRequest request) {
        requireDocumentListingAllowed(request);
    }

    private void transition(
            ExchangeRequest request,
            ExchangeRequestStatus nextStatus,
            String eventType,
            String details,
            String documentReference,
            String actorId) {
        if (!canTransition(request.status(), nextStatus)) {
            throw new IllegalStateException(
                    "Invalid exchange request transition: " + request.status() + " -> " + nextStatus);
        }
        if (!repository.transition(request, nextStatus, documentReference)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Exchange request was updated by another operation");
        }
        repository.addEvent(request.id(), eventType, actorId, details);
    }

    private boolean canTransition(ExchangeRequestStatus current, ExchangeRequestStatus next) {
        return switch (current) {
            case PENDING -> Set.of(ExchangeRequestStatus.AWAITING_AUTHORIZATION,
                    ExchangeRequestStatus.AUTHORIZED, ExchangeRequestStatus.REJECTED,
                    ExchangeRequestStatus.EXPIRED, ExchangeRequestStatus.FAILED).contains(next);
            case AWAITING_AUTHORIZATION -> Set.of(ExchangeRequestStatus.AUTHORIZED,
                    ExchangeRequestStatus.REJECTED, ExchangeRequestStatus.EXPIRED,
                    ExchangeRequestStatus.FAILED).contains(next);
            case AUTHORIZED -> Set.of(ExchangeRequestStatus.COMPLETED,
                    ExchangeRequestStatus.EXPIRED, ExchangeRequestStatus.FAILED).contains(next);
            case REJECTED, EXPIRED, COMPLETED, FAILED -> false;
        };
    }

    private List<String> parseOptions(String values) {
        return Arrays.stream(values.split(","))
                .map(String::trim)
                .filter(value -> !value.isEmpty())
                .distinct()
                .toList();
    }

    @Transactional
    @Scheduled(fixedDelayString = "${app.exchange.expiry-check-ms:60000}")
    public void expirePendingRequests() {
        repository.expireAwaitingRequests(Instant.now());
    }

    private String authorizationEventDetail(ExchangeRequestStatus status) {
        return switch (status) {
            case AWAITING_AUTHORIZATION -> "Accès au document vérifié par G4 lors de sa consultation";
            case AUTHORIZED -> "Demande autorisée par le mode de démonstration";
            case REJECTED -> "Demande refusée par le mode de démonstration";
            case EXPIRED -> "Demande expirée selon le mode de démonstration";
            case FAILED -> "Échec technique du mécanisme d'autorisation";
            default -> "État d'autorisation reçu";
        };
    }
}
