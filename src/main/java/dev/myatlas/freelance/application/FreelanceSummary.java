package dev.myatlas.freelance.application;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;

import dev.myatlas.freelance.domain.FreelanceProjectStage;
import dev.myatlas.shared.money.MoneyJson;

/**
 * The side business in a period: target, pipeline, time and income. Income comes from finance {@code INCOME} goal
 * impacts only, each listed once; amounts are not summed across currencies and the estimated project value is never
 * part of it.
 */
@Schema(name = "FreelanceSummary")
public record FreelanceSummary(@Schema(requiredMode = RequiredMode.REQUIRED) LocalDate from,
		@Schema(requiredMode = RequiredMode.REQUIRED) LocalDate to,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true,
				description = "The profile's target, as entered") MoneyJson targetMonthlyIncome,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) LocalDate targetDate,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) Integer desiredProjectCount,
		@Schema(requiredMode = RequiredMode.REQUIRED) long activeProjectCount,
		@Schema(requiredMode = RequiredMode.REQUIRED,
				description = "Number of projects per stage (every stage, in pipeline order)") Map<FreelanceProjectStage, Long> projectsByStage,
		@Schema(requiredMode = RequiredMode.REQUIRED,
				description = "Open projects, and closed ones with time or income in the period; pipeline order, then name") List<FreelanceSummaryProject> projects,
		@Schema(requiredMode = RequiredMode.REQUIRED,
				description = "INCOME impacts of the profile's goal that no project links") List<FreelanceSummaryIncome> unassignedIncome,
		@Schema(requiredMode = RequiredMode.REQUIRED,
				description = "Per currency: monthly expected income (projects and unassigned) active in the period") List<MoneyJson> expectedMonthly,
		@Schema(requiredMode = RequiredMode.REQUIRED,
				description = "Per currency: monthly realised income (projects and unassigned) active in the period") List<MoneyJson> realisedMonthly) {
}
