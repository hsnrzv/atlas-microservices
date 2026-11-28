package dev.myatlas.goals.application;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;

import dev.myatlas.goals.GoalNodeRef;
import dev.myatlas.goals.GoalReward;
import dev.myatlas.goals.GoalStatus;
import dev.myatlas.goals.Progress;
import dev.myatlas.goals.ProgressPolicy;
import dev.myatlas.goals.domain.GoalPriority;
import dev.myatlas.ikigai.IkigaiAreaKey;
import dev.myatlas.shared.time.PlannedDate;

/** Goal detail (API-CONTRACT §9.5); {@code progress} is {@code null} when there is nothing to measure. */
@Schema(name = "Goal")
public record GoalView(@Schema(requiredMode = RequiredMode.REQUIRED) UUID id,
		@Schema(requiredMode = RequiredMode.REQUIRED) String title,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) String outcome,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) String description,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) IkigaiAreaKey primaryAreaKey,
		@Schema(requiredMode = RequiredMode.REQUIRED) List<SecondaryArea> secondaryAreas,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) GoalPriority priority,
		@Schema(requiredMode = RequiredMode.REQUIRED) GoalStatus status,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) PlannedDate startDate,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) PlannedDate targetDate,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) Integer expectedWeeklyEffortMinutes,
		@Schema(requiredMode = RequiredMode.REQUIRED) ProgressPolicy progressPolicy,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) BigDecimal manualProgressPercent,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) Progress progress,
		@Schema(requiredMode = RequiredMode.REQUIRED) int achievedWaypoints,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) GoalNodeRef nextAvailableNode,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) GoalReward reward,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) Instant completedAt,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) Instant archivedAt,
		@Schema(requiredMode = RequiredMode.REQUIRED) Instant createdAt,
		@Schema(requiredMode = RequiredMode.REQUIRED) Instant updatedAt,
		@Schema(requiredMode = RequiredMode.REQUIRED) long version) {
}
