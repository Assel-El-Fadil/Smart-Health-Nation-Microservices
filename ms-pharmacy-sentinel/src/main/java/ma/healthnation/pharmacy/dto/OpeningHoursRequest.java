package ma.healthnation.pharmacy.dto;

import java.time.LocalTime;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Full replacement of the weekly schedule for one pharmacy. */
public record OpeningHoursRequest(
        @NotNull @Size(max = 28) List<@Valid Slot> slots) {

    public record Slot(
            @NotNull @Min(1) @Max(7) Integer dayOfWeek,
            @NotNull LocalTime opensAt,
            @NotNull LocalTime closesAt) {
    }
}
