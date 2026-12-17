package dev.myatlas.capacity;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;

/**
 * Capacity of the seven days {@code weekStart}…{@code weekEnd} (BE-6.13): available, committed, free and planned
 * minutes, the items behind them, goal estimates without a plan, and conflicts. Without availability in effect,
 * {@code availableMinutes}, {@code availability} and {@code freeMinutes} are {@code null}.
 */
@Schema(name = "CapacitySummary")
public record CapacitySummary(@Schema(requiredMode = RequiredMode.REQUIRED) LocalDate weekStart,
		@Schema(requiredMode = RequiredMode.REQUIRED) LocalDate weekEnd,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) Integer availableMinutes,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) AvailabilityRef availability,
		@Schema(requiredMode = RequiredMode.REQUIRED) int committedMinutes,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true,
				description = "availableMinutes − committedMinutes; may be negative") Integer freeMinutes,
		@Schema(requiredMode = RequiredMode.REQUIRED) int plannedMinutes,
		@Schema(requiredMode = RequiredMode.REQUIRED) List<CommitmentTime> commitments,
		@Schema(requiredMode = RequiredMode.REQUIRED) List<PlannedTime> plans,
		@Schema(requiredMode = RequiredMode.REQUIRED) List<UnplannedEstimate> unplannedEstimates,
		@Schema(requiredMode = RequiredMode.REQUIRED) List<Conflict> conflicts) {

	/** The availability entry in effect on {@code weekStart}. */
	@Schema(name = "CapacitySummaryAvailability")
	public record AvailabilityRef(@Schema(requiredMode = RequiredMode.REQUIRED) LocalDate effectiveFrom,
			@Schema(requiredMode = RequiredMode.REQUIRED) AvailabilityMode mode) {
	}

	/** A commitment that takes place in the week. */
	@Schema(name = "CapacitySummaryCommitment")
	public record CommitmentTime(@Schema(requiredMode = RequiredMode.REQUIRED) UUID commitmentId,
			@Schema(requiredMode = RequiredMode.REQUIRED) String title,
			@Schema(requiredMode = RequiredMode.REQUIRED) int minutes) {
	}

	/** A time plan entry of an active goal in effect in the week; {@code nodeId} {@code null} is goal-level. */
	@Schema(name = "CapacitySummaryPlan")
	public record PlannedTime(@Schema(requiredMode = RequiredMode.REQUIRED) UUID goalId,
			@Schema(requiredMode = RequiredMode.REQUIRED) String goalTitle,
			@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) UUID nodeId,
			@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) String nodeTitle,
			@Schema(requiredMode = RequiredMode.REQUIRED) int minutesPerWeek) {
	}

	/** An active goal with an expected weekly effort but no plan entry in the week. */
	@Schema(name = "CapacitySummaryUnplannedEstimate")
	public record UnplannedEstimate(@Schema(requiredMode = RequiredMode.REQUIRED) UUID goalId,
			@Schema(requiredMode = RequiredMode.REQUIRED) String goalTitle,
			@Schema(requiredMode = RequiredMode.REQUIRED) int expectedWeeklyEffortMinutes) {
	}

	/** A problem with the week's numbers, in plain language; {@code minutes} is the uncovered time. */
	@Schema(name = "CapacitySummaryConflict")
	public record Conflict(@Schema(requiredMode = RequiredMode.REQUIRED) CapacityConflictType type,
			@Schema(requiredMode = RequiredMode.REQUIRED) int minutes,
			@Schema(requiredMode = RequiredMode.REQUIRED) String message) {
	}

}
