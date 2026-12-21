package dev.myatlas.dashboard.application;

import java.math.BigDecimal;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;

import dev.myatlas.finance.GoalImpactSummary;
import dev.myatlas.ikigai.IkigaiAreaKey;

/**
 * A relationship between a goal and a Life Dimension on the Connections page (API-CONTRACT §9.7b, FQ-15): the
 * {@code ASSOCIATION}s of {@code goal_ikigai_area} and, since Phase 6, a {@code POSSIBLE_IMPACT} on Finance per goal
 * financial impact.
 */
@Schema(name = "GoalConnection")
public record ConnectionView(
		@Schema(requiredMode = RequiredMode.REQUIRED, example = "6f1d2c8e-4b7a-4f0e-9a51-2d3c4b5a6e7f:CAREER",
				description = "Opaque and stable; an association is identified by its goal and Life Dimension, a "
						+ "possible impact by its goal and impact") String id,
		@Schema(requiredMode = RequiredMode.REQUIRED) UUID goalId,
		@Schema(requiredMode = RequiredMode.REQUIRED) String goalTitle,
		@Schema(requiredMode = RequiredMode.REQUIRED) IkigaiAreaKey areaKey,
		@Schema(requiredMode = RequiredMode.REQUIRED) Kind kind,
		@Schema(requiredMode = RequiredMode.REQUIRED,
				description = "true for the goal's primary Life Dimension") boolean primary,
		@Schema(requiredMode = RequiredMode.REQUIRED,
				description = "Confirmed by the owner; associations are always confirmed, possible impacts once "
						+ "COMMITTED or REALIZED") boolean verified,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true, example = "0.3",
				description = "Contribution weight of a secondary Life Dimension, 0 < weight ≤ 1 (FQ-20); "
						+ "null for the primary one, and for a secondary one without a weight (counts as 1)") BigDecimal weight,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true,
				description = "The financial impact of a POSSIBLE_IMPACT; null for associations") GoalImpactSummary impact) {

	/**
	 * The enum is extensible, so clients treat unknown values as "other" (API-CONTRACT §10).
	 */
	public enum Kind {

		ASSOCIATION, POSSIBLE_IMPACT

	}

}
