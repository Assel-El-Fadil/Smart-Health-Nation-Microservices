package ma.healthnation.pharmacy.controller;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import org.springframework.beans.factory.annotation.Autowired;
import ma.healthnation.pharmacy.entity.PharmacyEntity;
import ma.healthnation.pharmacy.service.PharmacyService;
import ma.healthnation.pharmacy.service.PharmacyScheduleService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/sentinel/public/pharmacies")
public class PublicPharmacyController {
    private final PharmacyService service;
    private final PharmacyScheduleService schedules;

    public PublicPharmacyController(PharmacyService service) {
        this(service, null);
    }

    @Autowired
    public PublicPharmacyController(PharmacyService service, PharmacyScheduleService schedules) {
        this.service = service;
        this.schedules = schedules;
    }

    @GetMapping
    public List<PublicOffice> list(@RequestParam(required = false) String q,
                                   @RequestParam(name = "province_code", required = false) String provinceCode,
                                   @RequestParam(defaultValue = "false") boolean onDuty,
                                   @RequestParam(required = false) Instant at) {
        return service.list(q, provinceCode, null, true).stream()
                .map(office -> PublicOffice.from(office, schedules == null ? null : schedules.publicStatus(office.code(), at)))
                .filter(office -> !onDuty || Boolean.TRUE.equals(office.isOnDuty()))
                .toList();
    }

    /** Compatibility overload used by service-level tests and older callers. */
    public List<PublicOffice> list(String q, String provinceCode) {
        return list(q, provinceCode, false, null);
    }

    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record PublicOffice(String pharmacyId, String name, String address, String provinceCode,
                               BigDecimal latitude, BigDecimal longitude,
                               PharmacyScheduleService.PublicSchedule openingHours,
                               Boolean isOpenNow, Boolean isOnDuty, Instant dutyUntil) {
        private static PublicOffice from(PharmacyEntity office, PharmacyScheduleService.PublicStatus status) {
            var schedule = status == null ? null : status.openingHours();
            return new PublicOffice(office.code(), office.name(), office.address(), office.provinceCode(),
                    office.latitude(), office.longitude(), schedule,
                    status == null ? null : status.isOpenNow(),
                    status == null ? null : status.isOnDuty(),
                    status == null ? null : status.dutyUntil());
        }
    }
}
