package dev.myatlas.goals.application;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.constraints.NotNull;

import dev.myatlas.goals.domain.UnlockCondition;

/** {@code PATCH …/unlock-condition}: all prerequisites ({@code ALL}) or at least one ({@code ANY}). */
@Schema(name = "UnlockConditionRequest")
public record UnlockConditionRequest(
		@Schema(requiredMode = RequiredMode.REQUIRED) @NotNull UnlockCondition unlockCondition) {
}
