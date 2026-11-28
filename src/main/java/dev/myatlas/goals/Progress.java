package dev.myatlas.goals;

import java.math.BigDecimal;
import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;

/**
 * Backend-derived progress (API-CONTRACT §9.5, PLAN-DATABASE §8.1). {@code percent} has one decimal; with the
 * {@code DERIVED} policy {@code countedWeight} of {@code totalWeight} gives the "2 of 5" detail. The optional members
 * are {@code null} where they do not apply (manual progress, area averages).
 */
public record Progress(
		@Schema(requiredMode = RequiredMode.REQUIRED, type = "string", example = "42.5",
				pattern = "^\\d{1,3}\\.\\d$") BigDecimal percent,
		@Schema(nullable = true) ProgressPolicy policy,
		@Schema(nullable = true, type = "string", example = "2") BigDecimal countedWeight,
		@Schema(nullable = true, type = "string", example = "5") BigDecimal totalWeight,
		@Schema(nullable = true) List<ExcludedNode> excludedNodes) {

	/** Only a percentage, e.g. an area average. */
	public static Progress percentOnly(BigDecimal percent) {
		return new Progress(percent, null, null, null, null);
	}

}
