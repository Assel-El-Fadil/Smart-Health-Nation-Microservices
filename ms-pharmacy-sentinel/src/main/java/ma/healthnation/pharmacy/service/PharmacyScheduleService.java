package ma.healthnation.pharmacy.service;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import jakarta.validation.Valid;
import ma.healthnation.pharmacy.dto.DutyProposalRequest;
import ma.healthnation.pharmacy.dto.DutyReviewRequest;
import ma.healthnation.pharmacy.dto.OpeningHoursRequest;
import ma.healthnation.pharmacy.entity.DutyStatus;
import ma.healthnation.pharmacy.entity.DutyType;
import ma.healthnation.pharmacy.repository.PharmacyScheduleRepository;
import ma.healthnation.pharmacy.repository.PharmacyScheduleRepository.Duty;
import ma.healthnation.pharmacy.repository.PharmacyScheduleRepository.OpeningSlot;
import ma.healthnation.pharmacy.repository.PharmacyScheduleRepository.OpeningSlotInput;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class PharmacyScheduleService {
    public static final String TIME_ZONE = "Africa/Casablanca";
    private static final ZoneId ZONE = ZoneId.of(TIME_ZONE);

    private final PharmacyScheduleRepository repository;

    public PharmacyScheduleService(PharmacyScheduleRepository repository) {
        this.repository = repository;
    }

    public ScheduleView view(String pharmacyCode) {
        return new ScheduleView(pharmacyCode, TIME_ZONE,
                repository.openingHours(pharmacyCode).stream().map(OpeningView::of).toList(),
                repository.duties(pharmacyCode, null).stream().map(DutyView::of).toList());
    }

    @Transactional
    public ScheduleView replaceOpeningHours(String pharmacyCode, @Valid OpeningHoursRequest request, String actorUid) {
        List<OpeningSlotInput> slots = normalizeSlots(request.slots());
        repository.replaceOpeningHours(pharmacyCode, slots, actorUid,
                "{\"slot_count\":" + slots.size() + "}");
        return view(pharmacyCode);
    }

    @Transactional
    public DutyView proposeDuty(String pharmacyCode, DutyProposalRequest request, String actorUid) {
        validateWindow(request.startsAt(), request.endsAt());
        if (request.dutyType() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Le type de garde est obligatoire.");
        }
        UUID id = repository.insertDuty(pharmacyCode, request.startsAt(), request.endsAt(), request.dutyType(),
                actorUid, cleanNote(request.note()));
        return repository.findDuty(id).map(DutyView::of)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                        "La proposition de garde n'a pas pu être relue."));
    }

    @Transactional
    public DutyView cancelDuty(String pharmacyCode, UUID id, String actorUid) {
        if (!repository.cancelPendingDuty(id, pharmacyCode, actorUid)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Cette garde n'est plus en attente ou ne vous appartient pas.");
        }
        return repository.findDuty(id).map(DutyView::of)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Garde introuvable."));
    }

    public List<DutyView> reviewQueue() {
        return repository.reviewQueue(DutyStatus.PENDING).stream().map(DutyView::of).toList();
    }

    @Transactional
    public DutyView reviewDuty(UUID id, DutyStatus target, DutyReviewRequest request, String actorUid) {
        if (target != DutyStatus.PUBLISHED && target != DutyStatus.REJECTED) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Décision de garde invalide.");
        }
        if (target == DutyStatus.REJECTED && (request == null || request.note() == null || request.note().isBlank())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Le motif du refus est obligatoire.");
        }
        return repository.reviewDuty(id, target, actorUid, cleanNote(request == null ? null : request.note()))
                .map(DutyView::of)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT,
                        "Cette garde a déjà été examinée ou n'existe pas."));
    }

    public PublicStatus publicStatus(String pharmacyCode, Instant at) {
        Instant instant = at == null ? Instant.now() : at;
        List<OpeningSlot> hours = repository.openingHours(pharmacyCode);
        List<Duty> published = repository.publishedDuties(pharmacyCode);
        PublicSchedule schedule = hours.isEmpty() ? null : PublicSchedule.of(hours);
        Boolean openNow = schedule == null ? null : schedule.isOpenAt(instant);
        Boolean onDuty = published.isEmpty() ? null : false;
        Instant dutyUntil = null;
        for (Duty duty : published) {
            if (!duty.startsAt().isAfter(instant) && duty.endsAt().isAfter(instant)) {
                onDuty = true;
                openNow = true;
                if (dutyUntil == null || duty.endsAt().isBefore(dutyUntil)) dutyUntil = duty.endsAt();
            }
        }
        return new PublicStatus(schedule, openNow, onDuty, dutyUntil);
    }

    private static List<OpeningSlotInput> normalizeSlots(List<OpeningHoursRequest.Slot> slots) {
        Set<String> seen = new HashSet<>();
        List<OpeningSlotInput> normalized = new ArrayList<>();
        for (OpeningHoursRequest.Slot slot : slots) {
            if (!slot.closesAt().isAfter(slot.opensAt())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "L'heure de fermeture doit être après l'heure d'ouverture.");
            }
            String key = slot.dayOfWeek() + "|" + slot.opensAt() + "|" + slot.closesAt();
            if (!seen.add(key)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Un créneau horaire est dupliqué.");
            }
            normalized.add(new OpeningSlotInput(slot.dayOfWeek(), slot.opensAt(), slot.closesAt()));
        }
        normalized.sort(java.util.Comparator.comparingInt(OpeningSlotInput::dayOfWeek)
                .thenComparing(OpeningSlotInput::opensAt));
        return normalized;
    }

    private static void validateWindow(Instant startsAt, Instant endsAt) {
        if (startsAt == null || endsAt == null || !endsAt.isAfter(startsAt)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "La fin de la garde doit être après son début.");
        }
        if (endsAt.isAfter(startsAt.plusSeconds(7 * 24 * 60 * 60L))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Une garde ne peut pas dépasser sept jours.");
        }
    }

    private static String cleanNote(String note) {
        return note == null || note.isBlank() ? null : note.strip();
    }

    public record ScheduleView(String pharmacyCode, String timezone, List<OpeningView> openingHours,
                               List<DutyView> duties) {}

    public record OpeningView(long id, int dayOfWeek, LocalTime opensAt, LocalTime closesAt,
                              String updatedBy, java.time.OffsetDateTime updatedAt) {
        static OpeningView of(OpeningSlot slot) {
            return new OpeningView(slot.id(), slot.dayOfWeek(), slot.opensAt(), slot.closesAt(),
                    slot.updatedBy(), slot.updatedAt());
        }
    }

    public record DutyView(UUID id, String pharmacyCode, Instant startsAt, Instant endsAt, DutyType dutyType,
                           DutyStatus status, String proposedByUid, String reviewedByUid, Instant reviewedAt,
                           String reviewNote, java.time.OffsetDateTime createdAt,
                           java.time.OffsetDateTime updatedAt) {
        static DutyView of(Duty duty) {
            return new DutyView(duty.id(), duty.pharmacyCode(), duty.startsAt(), duty.endsAt(), duty.dutyType(),
                    duty.status(), duty.proposedByUid(), duty.reviewedByUid(), duty.reviewedAt(), duty.reviewNote(),
                    duty.createdAt(), duty.updatedAt());
        }
    }

    public record PublicStatus(PublicSchedule openingHours, Boolean isOpenNow, Boolean isOnDuty,
                               Instant dutyUntil) {}

    public record PublicSchedule(String timezone, Map<String, List<PublicTimeSlot>> weekly) {
        static PublicSchedule of(List<OpeningSlot> slots) {
            Map<String, List<PublicTimeSlot>> weekly = new LinkedHashMap<>();
            for (DayOfWeek day : DayOfWeek.values()) weekly.put(day.name(), new ArrayList<>());
            for (OpeningSlot slot : slots) {
                weekly.get(DayOfWeek.of(slot.dayOfWeek()).name())
                        .add(new PublicTimeSlot(slot.opensAt().toString(), slot.closesAt().toString()));
            }
            return new PublicSchedule(TIME_ZONE, weekly);
        }

        boolean isOpenAt(Instant instant) {
            LocalDateTime local = LocalDateTime.ofInstant(instant, ZONE);
            String day = local.getDayOfWeek().name();
            LocalTime time = local.toLocalTime();
            return weekly.getOrDefault(day, List.of()).stream().anyMatch(slot ->
                    !time.isBefore(LocalTime.parse(slot.opens())) && time.isBefore(LocalTime.parse(slot.closes())));
        }
    }

    public record PublicTimeSlot(String opens, String closes) {}
}
