package dev.myatlas.goals.application;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;

import dev.myatlas.goals.GoalReward;
import dev.myatlas.goals.NodeStatus;
import dev.myatlas.goals.NodeType;
import dev.myatlas.goals.Progress;
import dev.myatlas.goals.ProgressPolicy;
import dev.myatlas.goals.domain.UnlockCondition;
import dev.myatlas.shared.time.PlannedDate;

/**
 * A goal node (API-CONTRACT §9.6). {@code availability} is derived from dependencies; {@code progress} is
 * {@code null} for a leaf with the {@code DERIVED} policy and when nothing below is measurable.
 */
@Schema(name = "GoalNode")
public record NodeView(@Schema(requiredMode = RequiredMode.REQUIRED) UUID id,
		@Schema(requiredMode = RequiredMode.REQUIRED) UUID goalId,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) UUID parentId,
		@Schema(requiredMode = RequiredMode.REQUIRED) NodeType nodeType,
		@Schema(requiredMode = RequiredMode.REQUIRED) String title,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) String outcome,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) String description,
		@Schema(requiredMode = RequiredMode.REQUIRED) NodeStatus status,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) PlannedDate startDate,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) PlannedDate dueDate,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) Integer effortEstimateMinutes,
		@Schema(requiredMode = RequiredMode.REQUIRED) BigDecimal progressWeight,
		@Schema(requiredMode = RequiredMode.REQUIRED) ProgressPolicy progressPolicy,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) BigDecimal manualProgressPercent,
		@Schema(requiredMode = RequiredMode.REQUIRED) UnlockCondition unlockCondition,
		@Schema(requiredMode = RequiredMode.REQUIRED) int sortOrder,
		@Schema(requiredMode = RequiredMode.REQUIRED) NodeAvailabilityView availability,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) Progress progress,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) GoalReward reward,
		@Schema(requiredMode = RequiredMode.REQUIRED) int childCount,
		@Schema(requiredMode = RequiredMode.REQUIRED) long noteCount,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) Instant completedAt,
		@Schema(requiredMode = RequiredMode.REQUIRED) Instant createdAt,
		@Schema(requiredMode = RequiredMode.REQUIRED) Instant updatedAt,
		@Schema(requiredMode = RequiredMode.REQUIRED) long version) {
}
