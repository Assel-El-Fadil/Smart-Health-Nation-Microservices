package ma.healthnation.pharmacy.controller;

import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import ma.healthnation.pharmacy.dto.DutyProposalRequest;
import ma.healthnation.pharmacy.dto.DutyReviewRequest;
import ma.healthnation.pharmacy.dto.OpeningHoursRequest;
import ma.healthnation.pharmacy.entity.DutyStatus;
import ma.healthnation.pharmacy.service.PharmacyScheduleService;
import ma.healthnation.pharmacy.service.PharmacyScheduleService.DutyView;
import ma.healthnation.pharmacy.service.PharmacyScheduleService.ScheduleView;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
public class PharmacyScheduleController {
    private final PharmacyScheduleService schedules;
    private final PharmacyActorContextResolver actors;

    public PharmacyScheduleController(PharmacyScheduleService schedules, PharmacyActorContextResolver actors) {
        this.schedules = schedules;
        this.actors = actors;
    }

    @GetMapping("/api/v1/sentinel/pharmacist/offices/{office}/schedule")
    public ScheduleView mine(@AuthenticationPrincipal Jwt jwt, @PathVariable String office) {
        return schedules.view(actors.resolve(jwt, office).officeCode());
    }

    @PutMapping("/api/v1/sentinel/pharmacist/offices/{office}/schedule/opening-hours")
    public ScheduleView replaceHours(@AuthenticationPrincipal Jwt jwt, @PathVariable String office,
                                     @Valid @RequestBody OpeningHoursRequest request) {
        var actor = actors.resolve(jwt, office);
        return schedules.replaceOpeningHours(actor.officeCode(), request, actor.uid());
    }

    @PostMapping("/api/v1/sentinel/pharmacist/offices/{office}/schedule/duties")
    @ResponseStatus(HttpStatus.CREATED)
    public DutyView proposeDuty(@AuthenticationPrincipal Jwt jwt, @PathVariable String office,
                                @Valid @RequestBody DutyProposalRequest request) {
        var actor = actors.resolve(jwt, office);
        return schedules.proposeDuty(actor.officeCode(), request, actor.uid());
    }

    @DeleteMapping("/api/v1/sentinel/pharmacist/offices/{office}/schedule/duties/{id}")
    public DutyView cancelDuty(@AuthenticationPrincipal Jwt jwt, @PathVariable String office,
                               @PathVariable UUID id) {
        var actor = actors.resolve(jwt, office);
        return schedules.cancelDuty(actor.officeCode(), id, actor.uid());
    }

    @GetMapping("/api/v1/sentinel/admin/duty-roster")
    public List<DutyView> reviewQueue(@AuthenticationPrincipal Jwt jwt) {
        PharmacyController.requireAdmin(jwt);
        return schedules.reviewQueue();
    }

    @PostMapping("/api/v1/sentinel/admin/duty-roster/{id}/publish")
    public DutyView publish(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
                            @Valid @RequestBody(required = false) DutyReviewRequest request) {
        PharmacyController.requireAdmin(jwt);
        return schedules.reviewDuty(id, DutyStatus.PUBLISHED, request, actorUid(jwt));
    }

    @PostMapping("/api/v1/sentinel/admin/duty-roster/{id}/reject")
    public DutyView reject(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
                           @Valid @RequestBody DutyReviewRequest request) {
        PharmacyController.requireAdmin(jwt);
        return schedules.reviewDuty(id, DutyStatus.REJECTED, request, actorUid(jwt));
    }

    private static String actorUid(Jwt jwt) {
        String uid = jwt == null ? null : jwt.getClaimAsString("uid");
        return uid == null || uid.isBlank() ? jwt.getSubject() : uid;
    }
}
