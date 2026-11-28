package dev.myatlas.goals.application;

import java.util.List;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;

/** {@code GET /goals/{goalId}/tree}: all nodes, flat, depth first in plan order (bounded by B-12). */
@Schema(name = "GoalTree")
public record GoalTreeView(@Schema(requiredMode = RequiredMode.REQUIRED) UUID goalId,
		@Schema(requiredMode = RequiredMode.REQUIRED) long goalVersion,
		@Schema(requiredMode = RequiredMode.REQUIRED) List<NodeView> nodes) {
}
