package dev.myatlas.fitness.application;

import java.time.LocalDate;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;

import dev.myatlas.fitness.domain.FitnessUnit;
import dev.myatlas.fitness.domain.MetricProgressCalculator.Reading;

/** A dated value of a metric (its first or latest entry). */
@Schema(name = "FitnessMetricReading")
public record FitnessMetricReading(@Schema(requiredMode = RequiredMode.REQUIRED) LocalDate measuredOn,
		@Schema(requiredMode = RequiredMode.REQUIRED) FitnessMeasuredValue value) {

	static FitnessMetricReading of(Reading reading, FitnessUnit unit) {
		return reading == null ? null
				: new FitnessMetricReading(reading.measuredOn(), FitnessMeasuredValue.of(reading.value(), unit));
	}

}
