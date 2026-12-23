package dev.myatlas.freelance.application;

import java.util.List;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;

import dev.myatlas.freelance.domain.FreelanceProjectStage;

/** A project in the summary with the time logged in the period and its linked income. */
@Schema(name = "FreelanceSummaryProject")
public record FreelanceSummaryProject(@Schema(requiredMode = RequiredMode.REQUIRED) UUID projectId,
		@Schema(requiredMode = RequiredMode.REQUIRED) String name,
		@Schema(requiredMode = RequiredMode.REQUIRED) FreelanceProjectStage stage,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) UUID goalId,
		@Schema(requiredMode = RequiredMode.REQUIRED) long minutesInPeriod,
		@Schema(requiredMode = RequiredMode.REQUIRED,
				description = "Linked income not yet realised (PLANNED, SCENARIO, COMMITTED)") List<FreelanceSummaryIncome> expected,
		@Schema(requiredMode = RequiredMode.REQUIRED,
				description = "Linked income already realised (REALIZED)") List<FreelanceSummaryIncome> realised) {
}
