package dev.myatlas.freelance.application;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;

import dev.myatlas.freelance.domain.FreelanceProject;
import dev.myatlas.freelance.domain.FreelanceProjectStage;
import dev.myatlas.shared.money.MoneyJson;

/** A side-business project. */
@Schema(name = "FreelanceProject")
public record FreelanceProjectView(@Schema(requiredMode = RequiredMode.REQUIRED) UUID id,
		@Schema(requiredMode = RequiredMode.REQUIRED) String name,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) String clientLabel,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) String kind,
		@Schema(requiredMode = RequiredMode.REQUIRED) FreelanceProjectStage stage,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) LocalDate closedOn,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true,
				description = "Information only") MoneyJson estimatedValue,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) LocalDate expectedStart,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) LocalDate expectedEnd,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) UUID goalId,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) UUID nodeId,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) String notes,
		@Schema(requiredMode = RequiredMode.REQUIRED) Instant createdAt,
		@Schema(requiredMode = RequiredMode.REQUIRED) Instant updatedAt,
		@Schema(requiredMode = RequiredMode.REQUIRED) long version) {

	static FreelanceProjectView of(FreelanceProject project) {
		return new FreelanceProjectView(project.getId(), project.getName(), project.getClientLabel(),
				project.getKind(), project.getStage(), project.getClosedOn(), MoneyJson.of(project.getEstimatedValue()),
				project.getExpectedStart(), project.getExpectedEnd(), project.getGoalLink().goalId(),
				project.getGoalLink().nodeId(), project.getNotes(), project.getCreatedAt(), project.getUpdatedAt(),
				project.getVersion());
	}

}
