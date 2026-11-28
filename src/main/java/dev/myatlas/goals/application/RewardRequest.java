package dev.myatlas.goals.application;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** {@code PUT …/reward}: sets the one reward of a goal or node. */
@Schema(name = "RewardRequest")
public record RewardRequest(@Schema(requiredMode = RequiredMode.REQUIRED, maxLength = 500,
		example = "Weekend trip") @NotBlank @Size(max = 500) String description) {
}
