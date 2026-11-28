package dev.myatlas.goals;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;

/** The reward (UI: Milestone Award) of a goal or node, as embedded in goal and node responses. */
public record GoalReward(@Schema(requiredMode = RequiredMode.REQUIRED) String description,
		@Schema(requiredMode = RequiredMode.REQUIRED) RewardStatus status) {
}
