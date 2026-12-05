package ma.smarthealth.g5.discharge.service;

import ma.smarthealth.g5.discharge.client.g4.G4DpiClient;
import ma.smarthealth.g5.discharge.dto.request.CreateDischargeRequest;
import ma.smarthealth.g5.discharge.dto.response.DischargeDetailsResponse;
import ma.smarthealth.g5.discharge.exception.DischargeAlreadyExistsException;
import ma.smarthealth.g5.discharge.exception.DpiServiceUnavailableException;
import ma.smarthealth.g5.discharge.repository.DischargeWorkflowRepository;
import ma.smarthealth.g5.discharge.security.CurrentUserProvider;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import java.sql.SQLException;
import java.util.regex.Pattern;

@Service
public class MedicalDischargeService {
    private static final Pattern MYSQL_DUPLICATE_KEY = Pattern.compile("(?i).*\\bfor key ['`]((?:[^'`]+\\.)?uq_discharge_encounter)['`].*");
    private final CurrentUserProvider users;
    private final ObjectProvider<G4DpiClient> clients;
    private final EncounterEligibilityPolicy policy;
    private final DischargeWorkflowRepository workflows;
    private final DischargeCreationWriter writer;

    public MedicalDischargeService(CurrentUserProvider users, ObjectProvider<G4DpiClient> clients,
            EncounterEligibilityPolicy policy, DischargeWorkflowRepository workflows, DischargeCreationWriter writer) {
        this.users = users; this.clients = clients; this.policy = policy; this.workflows = workflows; this.writer = writer;
    }

    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public DischargeDetailsResponse createDischarge(CreateDischargeRequest request) {
        var user = users.requireDoctor();
        G4DpiClient client = clients.getIfAvailable();
        if (client == null) throw new DpiServiceUnavailableException();
        var encounter = client.getEncounterById(request.encounterId());
        policy.verify(encounter, request.encounterId(), user);
        if (workflows.existsByEncounterId(encounter.encounterId())) throw new DischargeAlreadyExistsException();
        try {
            return writer.create(encounter, user);
        } catch (RuntimeException exception) {
            // The writer's transaction has already ended; do not use a rollback-only transaction.
            if (isEncounterUniqueViolation(exception)) throw new DischargeAlreadyExistsException();
            throw exception;
        }
    }

    static boolean isEncounterUniqueViolation(Throwable exception) {
        for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
            if (cause instanceof SQLException sql && sql.getErrorCode() == 1062 && sql.getMessage() != null
                    && MYSQL_DUPLICATE_KEY.matcher(sql.getMessage()).matches()) return true;
        }
        return false;
    }
}
