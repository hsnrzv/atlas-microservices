package dev.myatlas.shared.measurement;

import java.math.BigDecimal;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.constraints.NotNull;

/** A value with its unit, e.g. {@code { "value": "72.5", "unit": "KG" }}. */
public record Measurement(
		@Schema(requiredMode = RequiredMode.REQUIRED, example = "72.5") @NotNull BigDecimal value,
		@Schema(requiredMode = RequiredMode.REQUIRED) @NotNull MeasurementUnit unit) {

	public static Measurement of(String value, MeasurementUnit unit) {
		return new Measurement(new BigDecimal(value), unit);
	}

	public boolean hasDimension(MeasurementUnit.Dimension dimension) {
		return unit != null && unit.dimension() == dimension;
	}

}
