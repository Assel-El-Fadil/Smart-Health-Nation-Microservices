package ma.healthnation.pharmacy.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import ma.healthnation.pharmacy.entity.DutyStatus;
import ma.healthnation.pharmacy.entity.DutyType;
import ma.healthnation.pharmacy.repository.PharmacyScheduleRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class PharmacyScheduleServiceTest {
    @Mock
    PharmacyScheduleRepository repository;

    @Test
    void publicStatusCombinesWeeklyHoursAndPublishedDuty() {
        var updatedAt = OffsetDateTime.of(2026, 12, 13, 10, 0, 0, 0, ZoneOffset.UTC);
        when(repository.openingHours("P-001")).thenReturn(List.of(
                new PharmacyScheduleRepository.OpeningSlot(1, "P-001", 1,
                        LocalTime.of(8, 0), LocalTime.of(18, 0), true, "pharmacien", updatedAt)));
        var dutyEnd = Instant.parse("2026-12-15T05:00:00Z");
        when(repository.publishedDuties("P-001")).thenReturn(List.of(
                new PharmacyScheduleRepository.Duty(UUID.randomUUID(), "P-001",
                        Instant.parse("2026-12-14T08:00:00Z"), dutyEnd, DutyType.WEEKEND,
                        DutyStatus.PUBLISHED, "pharmacien", "admin", Instant.parse("2026-12-13T10:00:00Z"),
                        null, updatedAt, updatedAt)));

        var service = new PharmacyScheduleService(repository);
        var status = service.publicStatus("P-001", Instant.parse("2026-12-14T09:00:00Z"));

        assertTrue(status.isOpenNow());
        assertTrue(status.isOnDuty());
        assertEquals(dutyEnd, status.dutyUntil());
        assertEquals(1, status.openingHours().weekly().get("MONDAY").size());

        assertTrue(service.publicStatus("P-001", dutyEnd.minusSeconds(1)).isOpenNow());
        var afterDuty = service.publicStatus("P-001", dutyEnd);
        assertFalse(afterDuty.isOnDuty());
        assertFalse(afterDuty.isOpenNow());
        assertNull(afterDuty.dutyUntil());

        when(repository.openingHours("P-001")).thenReturn(List.of());
        assertTrue(service.publicStatus("P-001", dutyEnd.minusSeconds(1)).isOpenNow());
        assertNull(service.publicStatus("P-001", dutyEnd).isOpenNow());
    }
}
