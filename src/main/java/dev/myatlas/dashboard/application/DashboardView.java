package dev.myatlas.dashboard.application;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;

import dev.myatlas.capacity.CapacitySummary;
import dev.myatlas.finance.MoneySnapshot;
import dev.myatlas.goals.AvailabilityState;
import dev.myatlas.goals.GoalReward;
import dev.myatlas.goals.NodeStatus;
import dev.myatlas.goals.NodeType;
import dev.myatlas.goals.Progress;
import dev.myatlas.ikigai.IkigaiAreaKey;
import dev.myatlas.shared.time.PlannedDate;

/** The "My Atlas" view model (API-CONTRACT §9.1, FQ-1…FQ-6). */
@Schema(name = "Dashboard")
public record DashboardView(@Schema(requiredMode = RequiredMode.REQUIRED) LocalDate today,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) Focus focus,
		@Schema(requiredMode = RequiredMode.REQUIRED) Summary summary,
		@Schema(requiredMode = RequiredMode.REQUIRED) List<LifeBalanceEntry> lifeBalance,
		@Schema(requiredMode = RequiredMode.REQUIRED) List<ActiveGoal> activeGoals,
		@Schema(requiredMode = RequiredMode.REQUIRED) List<Deadline> upcomingDeadlines,
		@Schema(requiredMode = RequiredMode.REQUIRED) List<NodeRef> inProgress,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true,
				description = "The current month; null without baseline items or impacts in it") MoneySnapshot moneySnapshot,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true,
				description = "The current week (Monday to Sunday); null without availability, commitments or plans") TimeCapacity timeCapacity,
		@Schema(requiredMode = RequiredMode.REQUIRED) List<Achievement> recentAchievements) {

	/**
	 * Planned hours against the owner's available hours in the week (project-instruction §5 item 7, §7.4); conflicts
	 * warn about overcommitment.
	 */
	@Schema(name = "DashboardTimeCapacity")
	public record TimeCapacity(@Schema(requiredMode = RequiredMode.REQUIRED) LocalDate weekStart,
			@Schema(requiredMode = RequiredMode.REQUIRED) LocalDate weekEnd,
			@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true,
					description = "null without availability in effect") Integer availableMinutes,
			@Schema(requiredMode = RequiredMode.REQUIRED) int committedMinutes,
			@Schema(requiredMode = RequiredMode.REQUIRED) int plannedMinutes,
			@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true,
					description = "availableMinutes − committedMinutes; may be negative") Integer freeMinutes,
			@Schema(requiredMode = RequiredMode.REQUIRED,
					description = "Expected weekly effort of active goals without a plan entry") int unplannedEstimateMinutes,
			@Schema(requiredMode = RequiredMode.REQUIRED) List<CapacitySummary.Conflict> conflicts) {
	}

	@Schema(name = "DashboardFocus")
	public record Focus(@Schema(requiredMode = RequiredMode.REQUIRED) UUID goalId,
			@Schema(requiredMode = RequiredMode.REQUIRED) UUID nodeId,
			@Schema(requiredMode = RequiredMode.REQUIRED) String title,
			@Schema(requiredMode = RequiredMode.REQUIRED, example = "NEXT_AVAILABLE_NODE") String reason) {
	}

	/** Totals for "At a glance" (FQ-3). */
	@Schema(name = "DashboardSummary")
	public record Summary(@Schema(requiredMode = RequiredMode.REQUIRED) int activeGoals,
			@Schema(requiredMode = RequiredMode.REQUIRED) int achievedWaypoints) {
	}

	/** An area with its active goals and their weighted average progress (FQ-2). */
	@Schema(name = "LifeBalanceEntry")
	public record LifeBalanceEntry(@Schema(requiredMode = RequiredMode.REQUIRED) IkigaiAreaKey areaKey,
			@Schema(requiredMode = RequiredMode.REQUIRED) String label,
			@Schema(requiredMode = RequiredMode.REQUIRED) int activeGoals,
			@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) Progress progress) {
	}

	@Schema(name = "DashboardGoal")
	public record ActiveGoal(@Schema(requiredMode = RequiredMode.REQUIRED) UUID id,
			@Schema(requiredMode = RequiredMode.REQUIRED) String title,
			@Schema(requiredMode = RequiredMode.REQUIRED) IkigaiAreaKey primaryAreaKey,
			@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) Progress progress,
			@Schema(requiredMode = RequiredMode.REQUIRED) int achievedWaypoints,
			@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) NextNode nextNode,
			@Schema(requiredMode = RequiredMode.REQUIRED) List<KeyDate> keyDates,
			@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) PlannedDate targetDate,
			@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) GoalReward reward) {
	}

	/** The goal's next node (FQ-1). */
	@Schema(name = "DashboardNextNode")
	public record NextNode(@Schema(requiredMode = RequiredMode.REQUIRED) UUID id,
			@Schema(requiredMode = RequiredMode.REQUIRED) String title,
			@Schema(requiredMode = RequiredMode.REQUIRED) NodeType nodeType,
			@Schema(requiredMode = RequiredMode.REQUIRED) NodeStatus status,
			@Schema(requiredMode = RequiredMode.REQUIRED) Availability availability,
			@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) PlannedDate dueDate,
			@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) Progress progress) {
	}

	@Schema(name = "DashboardAvailability")
	public record Availability(@Schema(requiredMode = RequiredMode.REQUIRED) AvailabilityState state) {
	}

	/** An open top-level Waypoint with its due date (FQ-6). */
	@Schema(name = "KeyDate")
	public record KeyDate(@Schema(requiredMode = RequiredMode.REQUIRED) UUID nodeId,
			@Schema(requiredMode = RequiredMode.REQUIRED) String title,
			@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) PlannedDate date) {
	}

	@Schema(name = "UpcomingDeadline")
	public record Deadline(@Schema(requiredMode = RequiredMode.REQUIRED) UUID goalId,
			@Schema(requiredMode = RequiredMode.REQUIRED) UUID nodeId,
			@Schema(requiredMode = RequiredMode.REQUIRED) String title,
			@Schema(requiredMode = RequiredMode.REQUIRED) PlannedDate dueDate) {
	}

	@Schema(name = "DashboardNodeRef")
	public record NodeRef(@Schema(requiredMode = RequiredMode.REQUIRED) UUID goalId,
			@Schema(requiredMode = RequiredMode.REQUIRED) UUID nodeId,
			@Schema(requiredMode = RequiredMode.REQUIRED) String title,
			@Schema(requiredMode = RequiredMode.REQUIRED) NodeType nodeType) {
	}

	@Schema(name = "RecentAchievement")
	public record Achievement(@Schema(requiredMode = RequiredMode.REQUIRED) UUID goalId,
			@Schema(requiredMode = RequiredMode.REQUIRED) UUID nodeId,
			@Schema(requiredMode = RequiredMode.REQUIRED) String title,
			@Schema(requiredMode = RequiredMode.REQUIRED) NodeType nodeType,
			@Schema(requiredMode = RequiredMode.REQUIRED) Instant completedAt) {
	}

}
