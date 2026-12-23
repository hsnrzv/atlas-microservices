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
import dev.myatlas.fitness.domain.MetricProgressCalculator;
import dev.myatlas.fitness.domain.MetricProgressCalculator.MetricProgress;

/** A fitness metric with its progress derived from its entries (the entries are read through their own page). */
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
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true,
				description = "The earliest entry; null without entries") FitnessMetricReading first,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true,
				description = "The most recent entry; null without entries") FitnessMetricReading latest,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true,
				description = "latest - first; null without entries") FitnessMeasuredValue change,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true,
				description = "target - latest (sign as is); null without a target or entries")
		FitnessMeasuredValue remainingToTarget,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true,
				description = "INCREASE: latest >= target; DECREASE: latest <= target; null for MAINTAIN, "
						+ "without a target or without entries") Boolean targetReached,
		@Schema(requiredMode = RequiredMode.REQUIRED) long entryCount,
		@Schema(requiredMode = RequiredMode.REQUIRED) Instant createdAt,
		@Schema(requiredMode = RequiredMode.REQUIRED) Instant updatedAt,
		@Schema(requiredMode = RequiredMode.REQUIRED) long version) {

	static FitnessMetricView of(FitnessMetric metric, FitnessMetricStats.Stats stats) {
		FitnessUnit unit = metric.getUnit();
		MetricProgress progress = MetricProgressCalculator.progress(metric.getDirection(), metric.getTargetValue(),
				stats.first(), stats.latest(), stats.count());
		return new FitnessMetricView(metric.getId(), metric.getName(), metric.getKind(), unit,
				metric.getDirection(), FitnessMeasuredValue.of(metric.getTargetValue(), unit),
				metric.getTargetDate(), metric.getGoalLink().goalId(), metric.getGoalLink().nodeId(),
				metric.getNotes(), FitnessMetricReading.of(progress.first(), unit),
				FitnessMetricReading.of(progress.latest(), unit), FitnessMeasuredValue.of(progress.change(), unit),
				FitnessMeasuredValue.of(progress.remainingToTarget(), unit), progress.targetReached(),
				progress.entryCount(), metric.getCreatedAt(), metric.getUpdatedAt(), metric.getVersion());
	}

}
