package dev.myatlas.fitness.application;

import java.math.BigDecimal;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;

import dev.myatlas.fitness.domain.FitnessUnit;

/** A fitness value with its unit, e.g. {@code { "value": "72.5", "unit": "KG" }} (API-CONTRACT §5). */
@Schema(name = "FitnessMeasuredValue",
		description = "A value in the metric's unit. Entered values are never negative; a change or the remainder "
				+ "to a target can be.")
public record FitnessMeasuredValue(@Schema(requiredMode = RequiredMode.REQUIRED, example = "72.5") BigDecimal value,
		@Schema(requiredMode = RequiredMode.REQUIRED) FitnessUnit unit) {

	/** Without insignificant trailing zeros ({@code "72.5"}, not the stored {@code 72.500}). */
	static FitnessMeasuredValue of(BigDecimal value, FitnessUnit unit) {
		if (value == null) {
			return null;
		}
		BigDecimal stripped = value.stripTrailingZeros();
		return new FitnessMeasuredValue(stripped.scale() < 0 ? stripped.setScale(0) : stripped, unit);
	}

}
