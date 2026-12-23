package dev.myatlas.fitness.application;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;

import dev.myatlas.fitness.domain.FitnessMetricEntry;
import dev.myatlas.fitness.domain.FitnessUnit;

/** A dated measurement of a metric. */
@Schema(name = "FitnessMetricEntry")
public record FitnessMetricEntryView(@Schema(requiredMode = RequiredMode.REQUIRED) UUID id,
		@Schema(requiredMode = RequiredMode.REQUIRED) UUID metricId,
		@Schema(requiredMode = RequiredMode.REQUIRED) LocalDate measuredOn,
		@Schema(requiredMode = RequiredMode.REQUIRED) FitnessMeasuredValue value,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) String note,
		@Schema(requiredMode = RequiredMode.REQUIRED) Instant createdAt) {

	static FitnessMetricEntryView of(FitnessMetricEntry entry, FitnessUnit unit) {
		return new FitnessMetricEntryView(entry.getId(), entry.getMetricId(), entry.getMeasuredOn(),
				FitnessMeasuredValue.of(entry.getValue(), unit), entry.getNote(), entry.getCreatedAt());
	}

}
