package dev.myatlas.profile;

import java.math.BigDecimal;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.constraints.NotNull;

import dev.myatlas.shared.validation.Range;

/** Body weight, e.g. {@code { "value": "72.5", "unit": "KG" }}. */
public record Weight(
		@Schema(requiredMode = RequiredMode.REQUIRED, example = "72.5") @NotNull @Range(min = "0",
				minInclusive = false, max = "9999.9", maxScale = 1) BigDecimal value,
		@Schema(requiredMode = RequiredMode.REQUIRED) @NotNull MassUnit unit) {
}
