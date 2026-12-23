package dev.myatlas.fitness.application;

import java.math.BigDecimal;
import java.time.LocalDate;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Body of {@code POST /fitness/metrics/{fitnessMetricId}/entries}; the value is in the metric's unit. */
@Schema(name = "FitnessMetricEntryRequest")
public record FitnessMetricEntryRequest(
		@Schema(requiredMode = RequiredMode.REQUIRED, description = "Not in the future") @NotNull LocalDate measuredOn,
		@Schema(requiredMode = RequiredMode.REQUIRED, type = "string", example = "72.5") @NotNull
		@DecimalMin("0") @Digits(integer = 9, fraction = 3) BigDecimal value,
		@Size(max = 1000) String note) {
}
