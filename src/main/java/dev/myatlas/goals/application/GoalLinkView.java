package dev.myatlas.goals.application;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;

import dev.myatlas.goals.domain.GoalLink;
import dev.myatlas.goals.domain.LinkType;

/** A typed link between two goals of the owner ({@code sourceGoalId} → {@code targetGoalId}). */
@Schema(name = "GoalLink")
public record GoalLinkView(@Schema(requiredMode = RequiredMode.REQUIRED) UUID id,
		@Schema(requiredMode = RequiredMode.REQUIRED) UUID sourceGoalId,
		@Schema(requiredMode = RequiredMode.REQUIRED) UUID targetGoalId,
		@Schema(requiredMode = RequiredMode.REQUIRED) LinkType linkType,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) String description,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) LocalDate effectiveFrom,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) LocalDate effectiveTo,
		@Schema(requiredMode = RequiredMode.REQUIRED) Instant createdAt,
		@Schema(requiredMode = RequiredMode.REQUIRED) long version) {

	static GoalLinkView of(GoalLink link) {
		return new GoalLinkView(link.getId(), link.getSourceGoalId(), link.getTargetGoalId(), link.getLinkType(),
				link.getDescription(), link.getEffectiveFrom(), link.getEffectiveTo(), link.getCreatedAt(),
				link.getVersion());
	}

}
