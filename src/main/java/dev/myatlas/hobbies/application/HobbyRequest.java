package dev.myatlas.hobbies.application;

import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import dev.myatlas.hobbies.domain.HobbyStatus;

/** {@code POST /hobbies} and {@code PUT /hobbies/{hobbyId}} (full replacement; assessments and sessions stay). */
@Schema(name = "HobbyRequest")
public record HobbyRequest(
		@Schema(requiredMode = RequiredMode.REQUIRED, maxLength = 120, example = "Guitar") @NotBlank @Size(
				max = 120) String name,
		@Schema(requiredMode = RequiredMode.REQUIRED, minimum = "1", maximum = "5",
				description = "1 highest to 5 lowest") @NotNull @Min(1) @Max(5) Integer priority,
		@Schema(nullable = true, description = "Default ACTIVE") HobbyStatus status,
		@Schema(nullable = true, maxLength = 500, example = "Play three songs at a friend's party") @Size(
				max = 500) String desiredOutcome,
		@Schema(nullable = true, minimum = "1", maximum = "5",
				description = "Self-assessed target level: 1 beginner to 5 expert") @Min(1) @Max(5) Integer targetLevel,
		@Schema(nullable = true, minimum = "1", maximum = "14",
				description = "Cadence target as a count; planned time is a capacity time plan on the goal") @Min(
						1) @Max(14) Integer targetSessionsPerWeek,
		@Schema(nullable = true, maxLength = 500, example = "Weekday evenings") @Size(max = 500) String timeWindows,
		@Schema(nullable = true) UUID goalId,
		@Schema(nullable = true, description = "A node of goalId, e.g. a milestone") UUID nodeId,
		@Schema(nullable = true, maxLength = 4000) @Size(max = 4000) String notes) {
}
