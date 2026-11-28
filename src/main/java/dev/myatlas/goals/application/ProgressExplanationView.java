package dev.myatlas.goals.application;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;

import dev.myatlas.goals.NodeStatus;
import dev.myatlas.goals.NodeType;
import dev.myatlas.goals.Progress;
import dev.myatlas.goals.ProgressPolicy;

/**
 * {@code GET /goals/{goalId}/progress}: the goal's progress and what every node contributes (PLAN-DATABASE §8.1).
 * A node's {@code percent} is {@code null} when it is not counted.
 */
@Schema(name = "ProgressExplanation")
public record ProgressExplanationView(@Schema(requiredMode = RequiredMode.REQUIRED) UUID goalId,
		@Schema(requiredMode = RequiredMode.REQUIRED) ProgressPolicy policy,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) Progress progress,
		@Schema(requiredMode = RequiredMode.REQUIRED) List<NodeContribution> nodes) {

	@Schema(name = "NodeContribution")
	public record NodeContribution(@Schema(requiredMode = RequiredMode.REQUIRED) UUID nodeId,
			@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) UUID parentId,
			@Schema(requiredMode = RequiredMode.REQUIRED) int depth,
			@Schema(requiredMode = RequiredMode.REQUIRED) NodeType nodeType,
			@Schema(requiredMode = RequiredMode.REQUIRED) String title,
			@Schema(requiredMode = RequiredMode.REQUIRED) NodeStatus status,
			@Schema(requiredMode = RequiredMode.REQUIRED) ProgressPolicy policy,
			@Schema(requiredMode = RequiredMode.REQUIRED) BigDecimal progressWeight,
			@Schema(requiredMode = RequiredMode.REQUIRED) boolean counted,
			@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) BigDecimal percent) {
	}

}
