package dev.myatlas.relationship.application;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;

import dev.myatlas.relationship.domain.LivingArrangement;
import dev.myatlas.relationship.domain.LivingPlan;
import dev.myatlas.relationship.domain.LivingPlanStatus;
import dev.myatlas.shared.time.PlannedDate;

/** A living plan with its requirements and how many of them are met. */
@Schema(name = "RelationshipLivingPlan")
public record LivingPlanView(@Schema(requiredMode = RequiredMode.REQUIRED) UUID id,
		@Schema(requiredMode = RequiredMode.REQUIRED) String title,
		@Schema(requiredMode = RequiredMode.REQUIRED) LivingArrangement currentArrangement,
		@Schema(requiredMode = RequiredMode.REQUIRED) LivingArrangement targetArrangement,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) PlannedDate targetDate,
		@Schema(requiredMode = RequiredMode.REQUIRED) LivingPlanStatus status,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) UUID goalId,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) UUID nodeId,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) String notes,
		@Schema(requiredMode = RequiredMode.REQUIRED, description = "In order") List<RequirementJson> requirements,
		@Schema(requiredMode = RequiredMode.REQUIRED, description = "Derived: requirements with met = true") int requirementsMet,
		@Schema(requiredMode = RequiredMode.REQUIRED, description = "Derived: number of requirements") int requirementsTotal,
		@Schema(requiredMode = RequiredMode.REQUIRED) Instant createdAt,
		@Schema(requiredMode = RequiredMode.REQUIRED) Instant updatedAt,
		@Schema(requiredMode = RequiredMode.REQUIRED) long version) {

	static LivingPlanView of(LivingPlan plan) {
		return new LivingPlanView(plan.getId(), plan.getTitle(), plan.getCurrentArrangement(),
				plan.getTargetArrangement(), plan.getTargetDate(), plan.getStatus(), plan.getGoalLink().goalId(),
				plan.getGoalLink().nodeId(), plan.getNotes(),
				plan.getRequirements().stream().map(RequirementJson::of).toList(), plan.requirementsMet(),
				plan.requirementsTotal(), plan.getCreatedAt(), plan.getUpdatedAt(), plan.getVersion());
	}

}
