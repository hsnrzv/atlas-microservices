package dev.myatlas.fitness.application;

import java.time.LocalDate;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import dev.myatlas.fitness.domain.FitnessTrainingKind;

/** {@code POST /fitness/sessions} and {@code PUT /fitness/sessions/{trainingSessionId}} (full replacement). */
@Schema(name = "FitnessTrainingSessionRequest")
public record FitnessTrainingSessionRequest(
		@Schema(requiredMode = RequiredMode.REQUIRED, description = "Not in the future") @NotNull LocalDate occurredOn,
		@Schema(requiredMode = RequiredMode.REQUIRED) @NotNull FitnessTrainingKind kind,
		@Schema(requiredMode = RequiredMode.REQUIRED, maxLength = 120, example = "Upper body") @NotBlank @Size(
				max = 120) String title,
		@Schema(requiredMode = RequiredMode.REQUIRED, minimum = "1", maximum = "1440") @NotNull @Min(1) @Max(
				1440) Integer durationMinutes,
		@Schema(nullable = true, minimum = "1", maximum = "10",
				description = "How hard it felt: 1 very easy to 10 maximal") @Min(1) @Max(10) Integer perceivedEffort,
		@Schema(nullable = true, maxLength = 1000) @Size(max = 1000) String note) {
}
