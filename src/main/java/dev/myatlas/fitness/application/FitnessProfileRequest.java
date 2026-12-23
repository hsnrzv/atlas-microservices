package dev.myatlas.fitness.application;

import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

/** {@code PUT /fitness/profile} (full replacement; blank texts are stored as {@code null}). */
@Schema(name = "FitnessProfileRequest")
public record FitnessProfileRequest(
		@Schema(nullable = true, minimum = "0", maximum = "14",
				description = "Training sessions per week today, as entered") @Min(0) @Max(14) Integer currentSessionsPerWeek,
		@Schema(nullable = true, minimum = "1", maximum = "14",
				description = "Cadence target (a count, not time; plan time with a capacity time plan)") @Min(1) @Max(14) Integer targetSessionsPerWeek,
		@Schema(nullable = true, minimum = "1", maximum = "5",
				description = "The owner's own judgement: 1 low to 5 high") @Min(1) @Max(5) Integer selfAssessedStrength,
		@Schema(nullable = true, maxLength = 200, example = "Wednesday and Sunday") @Size(max = 200) String restDays,
		@Schema(nullable = true, description = "The goal that plans the fitness journey") UUID goalId,
		@Schema(nullable = true, description = "A node of goalId, e.g. a milestone") UUID nodeId,
		@Schema(nullable = true, maxLength = 4000) @Size(max = 4000) String notes) {
}
