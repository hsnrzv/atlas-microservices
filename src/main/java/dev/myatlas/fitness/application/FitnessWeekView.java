package dev.myatlas.fitness.application;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;

import dev.myatlas.capacity.CapacitySummary;

/**
 * The training of one ISO week against the profile's cadence target, with the time planned for the fitness goal in
 * capacity and the week's capacity conflicts.
 */
@Schema(name = "FitnessWeek")
public record FitnessWeekView(@Schema(requiredMode = RequiredMode.REQUIRED, description = "Monday") LocalDate weekStart,
		@Schema(requiredMode = RequiredMode.REQUIRED, description = "Sunday") LocalDate weekEnd,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true,
				description = "From the profile; null without a target") Integer targetSessionsPerWeek,
		@Schema(requiredMode = RequiredMode.REQUIRED,
				description = "Training sessions that occurred in the week") int sessionCount,
		@Schema(requiredMode = RequiredMode.REQUIRED,
				description = "Their total duration") int sessionMinutes,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true,
				description = "sessionCount >= targetSessionsPerWeek; null without a target") Boolean targetMet,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true,
				description = "The profile's goal") UUID goalId,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true,
				description = "Minutes per week of the capacity time plans of goalId in effect in the week (0 when "
						+ "there are none or the goal is not active); null without a goal") Integer plannedMinutes,
		@Schema(requiredMode = RequiredMode.REQUIRED,
				description = "The week's capacity conflicts, as in GET /capacity/summary")
		List<CapacitySummary.Conflict> capacityConflicts) {
}
