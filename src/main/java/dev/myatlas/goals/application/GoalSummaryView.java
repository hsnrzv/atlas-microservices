package dev.myatlas.goals.application;

import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;

import dev.myatlas.goals.GoalNodeRef;
import dev.myatlas.goals.GoalReward;
import dev.myatlas.goals.GoalStatus;
import dev.myatlas.goals.Progress;
import dev.myatlas.ikigai.IkigaiAreaKey;
import dev.myatlas.shared.time.PlannedDate;

/** A goal in the list (API-CONTRACT §9.5). */
@Schema(name = "GoalSummary")
public record GoalSummaryView(@Schema(requiredMode = RequiredMode.REQUIRED) UUID id,
		@Schema(requiredMode = RequiredMode.REQUIRED) String title,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) IkigaiAreaKey primaryAreaKey,
		@Schema(requiredMode = RequiredMode.REQUIRED) GoalStatus status,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) PlannedDate targetDate,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) Progress progress,
		@Schema(requiredMode = RequiredMode.REQUIRED) int achievedWaypoints,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) GoalNodeRef nextAvailableNode,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) GoalReward reward,
		@Schema(requiredMode = RequiredMode.REQUIRED) long version) {
}
