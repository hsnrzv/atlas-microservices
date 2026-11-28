package dev.myatlas.goals.application;

import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.constraints.NotNull;

/** {@code POST /goals/{goalId}/dependencies}: {@code dependentNodeId} waits for {@code prerequisiteNodeId}. */
@Schema(name = "DependencyRequest")
public record DependencyRequest(@Schema(requiredMode = RequiredMode.REQUIRED) @NotNull UUID prerequisiteNodeId,
		@Schema(requiredMode = RequiredMode.REQUIRED) @NotNull UUID dependentNodeId) {
}
