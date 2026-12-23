package dev.myatlas.fitness.application;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;

import dev.myatlas.fitness.domain.FitnessMetric;
import dev.myatlas.fitness.domain.FitnessMetricDirection;
import dev.myatlas.fitness.domain.FitnessMetricKind;
import dev.myatlas.fitness.domain.FitnessUnit;

/** A fitness metric. */
@Schema(name = "FitnessMetric")
public record FitnessMetricView(@Schema(requiredMode = RequiredMode.REQUIRED) UUID id,
		@Schema(requiredMode = RequiredMode.REQUIRED) String name,
		@Schema(requiredMode = RequiredMode.REQUIRED) FitnessMetricKind kind,
		@Schema(requiredMode = RequiredMode.REQUIRED) FitnessUnit unit,
		@Schema(requiredMode = RequiredMode.REQUIRED) FitnessMetricDirection direction,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) FitnessMeasuredValue target,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) LocalDate targetDate,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) UUID goalId,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) UUID nodeId,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) String notes,
		@Schema(requiredMode = RequiredMode.REQUIRED) Instant createdAt,
		@Schema(requiredMode = RequiredMode.REQUIRED) Instant updatedAt,
		@Schema(requiredMode = RequiredMode.REQUIRED) long version) {

	static FitnessMetricView of(FitnessMetric metric) {
		return new FitnessMetricView(metric.getId(), metric.getName(), metric.getKind(), metric.getUnit(),
				metric.getDirection(), FitnessMeasuredValue.of(metric.getTargetValue(), metric.getUnit()),
				metric.getTargetDate(), metric.getGoalLink().goalId(), metric.getGoalLink().nodeId(),
				metric.getNotes(), metric.getCreatedAt(), metric.getUpdatedAt(), metric.getVersion());
	}

}
