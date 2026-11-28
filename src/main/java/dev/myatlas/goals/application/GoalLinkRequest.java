package dev.myatlas.goals.application;

import java.time.LocalDate;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import dev.myatlas.goals.domain.LinkType;

/** {@code POST /goals/{goalId}/links}: a typed link from this goal to another goal of the owner. */
@Schema(name = "GoalLinkRequest")
public record GoalLinkRequest(@Schema(requiredMode = RequiredMode.REQUIRED) @NotNull UUID targetGoalId,
		@Schema(requiredMode = RequiredMode.REQUIRED) @NotNull LinkType linkType,
		@Schema(nullable = true, maxLength = 500) @Size(max = 500) String description,
		@Schema(nullable = true) LocalDate effectiveFrom, @Schema(nullable = true) LocalDate effectiveTo) {
}
