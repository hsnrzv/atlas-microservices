package dev.myatlas.goals.application;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;

import dev.myatlas.goals.Progress;
import dev.myatlas.goals.RewardStatus;
import dev.myatlas.ikigai.IkigaiAreaKey;

/** Milestone Awards (API-CONTRACT §9.7a, FQ-16): the owner's rewards and achieved Waypoints. */
@Schema(name = "RewardOverview")
public record RewardOverviewView(@Schema(requiredMode = RequiredMode.REQUIRED) Counts summary,
		@Schema(requiredMode = RequiredMode.REQUIRED) List<Item> rewards,
		@Schema(requiredMode = RequiredMode.REQUIRED) List<AchievedWaypoint> achievedWaypoints) {

	@Schema(name = "RewardCounts")
	public record Counts(@Schema(requiredMode = RequiredMode.REQUIRED) int earned,
			@Schema(requiredMode = RequiredMode.REQUIRED) int planned,
			@Schema(requiredMode = RequiredMode.REQUIRED) int redeemed) {
	}

	/** A reward; {@code nodeId} {@code null} for the goal's own reward. */
	@Schema(name = "RewardItem")
	public record Item(@Schema(requiredMode = RequiredMode.REQUIRED) UUID goalId,
			@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) UUID nodeId,
			@Schema(requiredMode = RequiredMode.REQUIRED) String sourceTitle,
			@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) IkigaiAreaKey areaKey,
			@Schema(requiredMode = RequiredMode.REQUIRED) String description,
			@Schema(requiredMode = RequiredMode.REQUIRED) RewardStatus status,
			@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) Instant earnedAt,
			@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) Instant redeemedAt) {
	}

	/** A completed Milestone or Checkpoint (FQ-3). */
	@Schema(name = "AchievedWaypoint")
	public record AchievedWaypoint(@Schema(requiredMode = RequiredMode.REQUIRED) UUID goalId,
			@Schema(requiredMode = RequiredMode.REQUIRED) UUID nodeId,
			@Schema(requiredMode = RequiredMode.REQUIRED) String title,
			@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) IkigaiAreaKey areaKey,
			@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) Instant completedAt,
			@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) Progress progress) {
	}

}
