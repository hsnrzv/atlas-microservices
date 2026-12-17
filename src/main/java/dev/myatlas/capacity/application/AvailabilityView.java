package dev.myatlas.capacity.application;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;

import dev.myatlas.capacity.AvailabilityMode;
import dev.myatlas.capacity.domain.WeeklyAvailability;

/** The owner's availability entries, oldest {@code effectiveFrom} first; version 0 and empty before the first write. */
@Schema(name = "CapacityAvailability")
public record AvailabilityView(@Schema(requiredMode = RequiredMode.REQUIRED) List<Entry> entries,
		@Schema(requiredMode = RequiredMode.REQUIRED) long version) {

	/** Available time from {@code effectiveFrom} on, until the next entry. */
	@Schema(name = "CapacityAvailabilityEntry")
	public record Entry(@Schema(requiredMode = RequiredMode.REQUIRED) LocalDate effectiveFrom,
			@Schema(requiredMode = RequiredMode.REQUIRED) AvailabilityMode mode,
			@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true,
					description = "Minutes per week; WEEKLY_TOTAL only") Integer totalMinutes,
			@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true,
					description = "Minutes per weekday MONDAY…SUNDAY; PER_WEEKDAY only") Map<DayOfWeek, Integer> weekdayMinutes) {

		static Entry of(WeeklyAvailability entry) {
			return new Entry(entry.getEffectiveFrom(), entry.getMode(), entry.getTotalMinutes(),
					entry.getWeekdayMinutes());
		}

	}

}
