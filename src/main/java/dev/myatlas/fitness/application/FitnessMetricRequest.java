package dev.myatlas.fitness.application;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import dev.myatlas.fitness.domain.FitnessMetricDirection;
import dev.myatlas.fitness.domain.FitnessMetricKind;
import dev.myatlas.fitness.domain.FitnessUnit;

/** {@code POST /fitness/metrics} and {@code PUT /fitness/metrics/{fitnessMetricId}} (full replacement). */
@Schema(name = "FitnessMetricRequest")
public record FitnessMetricRequest(
		@Schema(requiredMode = RequiredMode.REQUIRED, maxLength = 120, example = "Body weight") @NotBlank @Size(
				max = 120) String name,
		@Schema(requiredMode = RequiredMode.REQUIRED) @NotNull FitnessMetricKind kind,
		@Schema(requiredMode = RequiredMode.REQUIRED,
				description = "Cannot change once the metric has entries; values are never converted") @NotNull FitnessUnit unit,
		@Schema(requiredMode = RequiredMode.REQUIRED) @NotNull FitnessMetricDirection direction,
		@Schema(nullable = true, type = "string", example = "70",
				description = "Target in the metric's unit, as entered (at most 3 decimals)") @DecimalMin("0") @Digits(
						integer = 9, fraction = 3) BigDecimal targetValue,
		@Schema(nullable = true) LocalDate targetDate,
		@Schema(nullable = true) UUID goalId,
		@Schema(nullable = true, description = "A node of goalId, e.g. a milestone") UUID nodeId,
		@Schema(nullable = true, maxLength = 4000) @Size(max = 4000) String notes) {
}
