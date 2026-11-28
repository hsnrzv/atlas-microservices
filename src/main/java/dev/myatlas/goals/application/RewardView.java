package dev.myatlas.goals.application;

import java.time.Instant;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;

import dev.myatlas.goals.RewardStatus;
import dev.myatlas.goals.domain.Reward;

/** The reward of a goal or node; the {@code ETag} is the goal's or node's version. */
@Schema(name = "RewardResponse")
public record RewardView(@Schema(requiredMode = RequiredMode.REQUIRED) String description,
		@Schema(requiredMode = RequiredMode.REQUIRED) RewardStatus status,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) Instant earnedAt,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) Instant redeemedAt) {

	static RewardView of(Reward reward) {
		return new RewardView(reward.getDescription(), reward.getStatus(), reward.getEarnedAt(),
				reward.getRedeemedAt());
	}

	/** The reward with the version of the goal or node that owns it ({@code ETag}). */
	public record Versioned(RewardView reward, long ownerVersion) {
	}

}
