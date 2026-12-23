package dev.myatlas.freelance.application;

import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;

import dev.myatlas.finance.GoalImpactSummary;
import dev.myatlas.finance.ImpactState;
import dev.myatlas.shared.money.Frequency;
import dev.myatlas.shared.money.MoneyJson;
import dev.myatlas.shared.time.PlannedDate;

/** A finance {@code INCOME} goal impact as finance returns it. */
@Schema(name = "FreelanceSummaryIncome")
public record FreelanceSummaryIncome(@Schema(requiredMode = RequiredMode.REQUIRED) UUID impactId,
		@Schema(requiredMode = RequiredMode.REQUIRED) UUID goalId,
		@Schema(requiredMode = RequiredMode.REQUIRED) String title,
		@Schema(requiredMode = RequiredMode.REQUIRED) ImpactState state,
		@Schema(requiredMode = RequiredMode.REQUIRED) MoneyJson money,
		@Schema(requiredMode = RequiredMode.REQUIRED) Frequency frequency,
		@Schema(requiredMode = RequiredMode.REQUIRED) PlannedDate effectiveFrom,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) PlannedDate effectiveTo) {

	static FreelanceSummaryIncome of(GoalImpactSummary impact) {
		return new FreelanceSummaryIncome(impact.impactId(), impact.goalId(), impact.title(), impact.state(),
				impact.money(), impact.frequency(), impact.effectiveFrom(), impact.effectiveTo());
	}

}
