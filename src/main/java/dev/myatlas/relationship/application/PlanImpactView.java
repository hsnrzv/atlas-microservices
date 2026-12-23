package dev.myatlas.relationship.application;

import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;

import dev.myatlas.finance.GoalImpactSummary;
import dev.myatlas.finance.ImpactCategory;
import dev.myatlas.finance.ImpactState;
import dev.myatlas.shared.money.Frequency;
import dev.myatlas.shared.money.MoneyJson;
import dev.myatlas.shared.time.PlannedDate;

/** A finance impact of the plan's goal as finance returns it; read only, edited through the finance API. */
@Schema(name = "RelationshipPlanImpact")
public record PlanImpactView(@Schema(requiredMode = RequiredMode.REQUIRED) UUID impactId,
		@Schema(requiredMode = RequiredMode.REQUIRED) String title,
		@Schema(requiredMode = RequiredMode.REQUIRED) ImpactCategory category,
		@Schema(requiredMode = RequiredMode.REQUIRED) ImpactState state,
		@Schema(requiredMode = RequiredMode.REQUIRED) MoneyJson money,
		@Schema(requiredMode = RequiredMode.REQUIRED) Frequency frequency,
		@Schema(requiredMode = RequiredMode.REQUIRED) PlannedDate effectiveFrom,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) PlannedDate effectiveTo,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true,
				description = "The owner's notes and assumptions") String notes) {

	static PlanImpactView of(GoalImpactSummary impact) {
		return new PlanImpactView(impact.impactId(), impact.title(), impact.category(), impact.state(),
				impact.money(), impact.frequency(), impact.effectiveFrom(), impact.effectiveTo(), impact.notes());
	}

}
