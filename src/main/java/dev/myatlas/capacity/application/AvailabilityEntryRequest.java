package dev.myatlas.capacity.application;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Map;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import dev.myatlas.capacity.AvailabilityMode;

/**
 * One availability entry of {@code PUT /capacity/availability}: {@code totalMinutes} for {@code WEEKLY_TOTAL}, or
 * {@code weekdayMinutes} with all seven days for {@code PER_WEEKDAY}.
 */
@Schema(name = "CapacityAvailabilityEntryRequest")
public record AvailabilityEntryRequest(
		@Schema(requiredMode = RequiredMode.REQUIRED, example = "2026-11-02") @NotNull LocalDate effectiveFrom,
		@Schema(requiredMode = RequiredMode.REQUIRED) @NotNull AvailabilityMode mode,
		@Schema(nullable = true, minimum = "0", maximum = "10080",
				description = "Minutes per week; WEEKLY_TOTAL only") @Min(0) @Max(10080) Integer totalMinutes,
		@Schema(nullable = true, description = "Minutes (0–1440) for each of the seven days MONDAY…SUNDAY; "
				+ "PER_WEEKDAY only") Map<DayOfWeek, Integer> weekdayMinutes) {
}
