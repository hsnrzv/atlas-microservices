package dev.myatlas.finance;

import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;

import dev.myatlas.shared.money.Frequency;
import dev.myatlas.shared.money.MoneyJson;
import dev.myatlas.shared.time.PlannedDate;

/** A goal's financial impact as entered by the owner, for the Connections page (FQ-15). */
@Schema(name = "ConnectionImpact")
public record GoalImpactSummary(@Schema(requiredMode = RequiredMode.REQUIRED) UUID impactId,
		@Schema(requiredMode = RequiredMode.REQUIRED) UUID goalId,
		@Schema(requiredMode = RequiredMode.REQUIRED) String title,
		@Schema(requiredMode = RequiredMode.REQUIRED) ImpactCategory category,
		@Schema(requiredMode = RequiredMode.REQUIRED) ImpactState state,
		@Schema(requiredMode = RequiredMode.REQUIRED) MoneyJson money,
		@Schema(requiredMode = RequiredMode.REQUIRED) Frequency frequency,
		@Schema(requiredMode = RequiredMode.REQUIRED) PlannedDate effectiveFrom,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) PlannedDate effectiveTo,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true,
				description = "The owner's notes and assumptions") String notes) {
}
