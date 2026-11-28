package dev.myatlas.goals.application;

import java.time.Instant;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;

import dev.myatlas.goals.domain.NodeDependency;

/** {@code dependentNodeId} waits for {@code prerequisiteNodeId} (same goal). */
@Schema(name = "GoalDependency")
public record DependencyView(@Schema(requiredMode = RequiredMode.REQUIRED) UUID id,
		@Schema(requiredMode = RequiredMode.REQUIRED) UUID goalId,
		@Schema(requiredMode = RequiredMode.REQUIRED) UUID prerequisiteNodeId,
		@Schema(requiredMode = RequiredMode.REQUIRED) UUID dependentNodeId,
		@Schema(requiredMode = RequiredMode.REQUIRED) Instant createdAt) {

	static DependencyView of(NodeDependency edge) {
		return new DependencyView(edge.getId(), edge.getGoalId(), edge.getPrerequisiteNodeId(),
				edge.getDependentNodeId(), edge.getCreatedAt());
	}

}
