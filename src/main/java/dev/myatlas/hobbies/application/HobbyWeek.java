package dev.myatlas.hobbies.application;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;

import dev.myatlas.capacity.CapacityConflictType;

/**
 * {@code GET /hobbies/week}: the ISO week (Monday–Sunday) of every {@code ACTIVE} hobby, its practice compared with its
 * cadence target and the capacity time planned for its goal. A read model; nothing is written.
 */
@Schema(name = "HobbyWeek")
public record HobbyWeek(@Schema(requiredMode = RequiredMode.REQUIRED, description = "Monday") LocalDate weekStart,
		@Schema(requiredMode = RequiredMode.REQUIRED, description = "Sunday") LocalDate weekEnd,
		@Schema(requiredMode = RequiredMode.REQUIRED,
				description = "One per ACTIVE hobby, by priority then name") List<Entry> entries,
		@Schema(requiredMode = RequiredMode.REQUIRED,
				description = "The week's capacity conflict types (week-level, not per hobby or goal)") List<CapacityConflictType> capacityConflicts) {

	/** One active hobby in the week. */
	@Schema(name = "HobbyWeekEntry")
	public record Entry(@Schema(requiredMode = RequiredMode.REQUIRED) UUID hobbyId,
			@Schema(requiredMode = RequiredMode.REQUIRED) String name,
			@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) Integer targetSessionsPerWeek,
			@Schema(requiredMode = RequiredMode.REQUIRED) int sessionsThisWeek,
			@Schema(requiredMode = RequiredMode.REQUIRED) int minutesThisWeek,
			@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true,
					description = "Minutes per week of the capacity plans of the hobby's goal in this week (goal and "
							+ "node level); null when the hobby has no goal") Integer plannedMinutes) {
	}

}
