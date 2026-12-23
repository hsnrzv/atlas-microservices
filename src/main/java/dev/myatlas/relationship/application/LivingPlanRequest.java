package dev.myatlas.relationship.application;

import java.util.List;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import dev.myatlas.relationship.domain.LivingArrangement;
import dev.myatlas.relationship.domain.LivingPlanStatus;
import dev.myatlas.shared.time.PlannedDate;

/**
 * {@code POST /relationship/living-plans} and {@code PUT /relationship/living-plans/{livingPlanId}} (full
 * replacement, including the requirements).
 */
@Schema(name = "RelationshipLivingPlanRequest")
public record LivingPlanRequest(
		@Schema(requiredMode = RequiredMode.REQUIRED, maxLength = 160,
				example = "Move in together") @NotBlank @Size(max = 160) String title,
		@Schema(requiredMode = RequiredMode.REQUIRED) @NotNull LivingArrangement currentArrangement,
		@Schema(requiredMode = RequiredMode.REQUIRED,
				description = "Must differ from currentArrangement unless either is OTHER") @NotNull LivingArrangement targetArrangement,
		@Schema(nullable = true, description = "Precision DAY, MONTH, QUARTER or YEAR") @Valid PlannedDate targetDate,
		@Schema(nullable = true, description = "Default EXPLORING") LivingPlanStatus status,
		@Schema(nullable = true, description = "The goal whose nodes carry the steps and whose finance impacts carry the money") UUID goalId,
		@Schema(nullable = true, description = "A node of goalId") UUID nodeId,
		@Schema(nullable = true, maxLength = 4000) @Size(max = 4000) String notes,
		@Schema(nullable = true, description = "In order; replaces all requirements (default none, at most 50)") List<@NotNull @Valid RequirementJson> requirements) {
}
