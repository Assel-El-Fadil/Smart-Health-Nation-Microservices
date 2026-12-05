package ma.smarthealth.g5.discharge.client;

import ma.smarthealth.g5.discharge.dto.CreateEncounterRequest;
import ma.smarthealth.g5.discharge.dto.EncounterSummaryDto;
import ma.smarthealth.g5.discharge.dto.PatientSummaryDto;
import ma.smarthealth.g5.discharge.exception.ApiException;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Local G4 adapter for standalone local development and testing.
 * Uses strictly fictional TEST-INS / ENC-DEMO records.
 */
@Component
@ConditionalOnProperty(name = "discharge.g4.use-local-adapter", havingValue = "true", matchIfMissing = true)
public class LocalG4DpiClient implements G4DpiClient {

    private static final String SOURCE = "LOCAL_ADAPTER";
    private final AtomicInteger encounterSeq = new AtomicInteger(100);

    private final Map<String, PatientSummaryDto> patients = Map.of(
        "TEST-INS-001", new PatientSummaryDto("TEST-INS-001", "Alaoui", "Salma", "F", "1990-05-14", SOURCE),
        "TEST-INS-002", new PatientSummaryDto("TEST-INS-002", "Bennani", "Karim", "M", "1978-11-02", SOURCE),
        "TEST-INS-003", new PatientSummaryDto("TEST-INS-003", "El Idrissi", "Nadia", "F", "1985-03-22", SOURCE)
    );

    private final List<EncounterSummaryDto> encounters = new CopyOnWriteArrayList<>(List.of(
        new EncounterSummaryDto(
            "ENC-DEMO-001", "TEST-INS-001", "IMP", "in-progress",
            "Hospitalisation cardiologie — suivi HTA",
            Instant.now().minus(3, ChronoUnit.DAYS), null,
            "TEST-INPE-001", "Dr. Youssef Bennani",
            "CHU-TET-01", "CHU Mohammed VI — Tétouan",
            List.of("Électrocardiogramme (ECG)", "Bilan biologique complet"),
            SOURCE
        ),
        new EncounterSummaryDto(
            "ENC-DEMO-002", "TEST-INS-002", "IMP", "in-progress",
            "Chirurgie ambulatoire — suture et surveillance",
            Instant.now().minus(2, ChronoUnit.DAYS), null,
            "TEST-INPE-002", "Dr. Amina Tazi",
            "CHU-TET-01", "CHU Mohammed VI — Tétouan",
            List.of("Suture de plaie superficielle"),
            SOURCE
        ),
        new EncounterSummaryDto(
            "ENC-DEMO-003", "TEST-INS-003", "AMB", "finished",
            "Consultation de médecine générale",
            Instant.now().minus(5, ChronoUnit.DAYS), Instant.now().minus(5, ChronoUnit.DAYS).plus(30, ChronoUnit.MINUTES),
            "TEST-INPE-001", "Dr. Youssef Bennani",
            "CHU-TET-01", "CHU Mohammed VI — Tétouan",
            List.of(),
            SOURCE
        )
    ));

    @Override
    public Optional<PatientSummaryDto> findPatientByIns(String ins) {
        if (ins == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(patients.get(ins.trim().toUpperCase()));
    }

    @Override
    public List<EncounterSummaryDto> findEncountersByPatientIns(String ins) {
        if (ins == null) {
            return List.of();
        }
        String normalized = ins.trim().toUpperCase();
        return encounters.stream()
            .filter(e -> e.patientIns().equalsIgnoreCase(normalized))
            .toList();
    }

    @Override
    public Optional<EncounterSummaryDto> findEncounterById(String encounterId) {
        if (encounterId == null) {
            return Optional.empty();
        }
        return encounters.stream()
            .filter(e -> e.encounterId().equalsIgnoreCase(encounterId.trim()))
            .findFirst();
    }

    @Override
    public EncounterSummaryDto createEncounter(CreateEncounterRequest request, String hospitalId) {
        String ins = request.patientIns().trim().toUpperCase();
        if (!patients.containsKey(ins)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "PATIENT_NOT_FOUND", "Aucun patient trouvé pour l'INS " + ins);
        }
        String id = "ENC-DEMO-" + encounterSeq.incrementAndGet();
        EncounterSummaryDto created = new EncounterSummaryDto(
            id, ins, request.encounterClass().trim().toUpperCase(), "in-progress",
            request.motif().trim(), Instant.now(), null,
            request.doctorInpe().trim(), request.doctorInpe().trim(),
            hospitalId, hospitalId, List.of(), SOURCE
        );
        encounters.add(0, created);
        return created;
    }

    @Override
    public boolean closeEncounter(String encounterId) {
        return encounterId != null && !encounterId.toUpperCase().endsWith("-SYNCFAIL");
    }
}
