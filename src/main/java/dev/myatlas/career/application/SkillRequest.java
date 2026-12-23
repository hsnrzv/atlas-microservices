package dev.myatlas.career.application;

import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** {@code POST /career/skills} and {@code PUT /career/skills/{skillId}} (full replacement). */
@Schema(name = "SkillRequest")
public record SkillRequest(
		@Schema(requiredMode = RequiredMode.REQUIRED, maxLength = 100, example = "Kubernetes") @NotBlank @Size(
				max = 100) String name,
		@Schema(nullable = true, maxLength = 100, example = "Cloud") @Size(max = 100) String category,
		@Schema(nullable = true, minimum = "1", maximum = "5",
				description = "Self-assessed target level: 1 beginner to 5 expert") @Min(1) @Max(5) Integer targetLevel,
		@Schema(nullable = true) UUID goalId,
		@Schema(nullable = true, description = "A node of goalId, e.g. the learning milestone") UUID nodeId,
		@Schema(nullable = true, maxLength = 2000) @Size(max = 2000) String notes) {
}
