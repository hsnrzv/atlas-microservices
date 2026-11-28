package dev.myatlas.goals.application;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;

import dev.myatlas.goals.GoalNodeRef;

/** {@code GET /goals/{goalId}/nodes/{nodeId}/tree}: the node, its breadcrumbs (top level first) and children. */
@Schema(name = "NodeFocus")
public record NodeFocusView(@Schema(requiredMode = RequiredMode.REQUIRED) NodeView node,
		@Schema(requiredMode = RequiredMode.REQUIRED) List<GoalNodeRef> breadcrumbs,
		@Schema(requiredMode = RequiredMode.REQUIRED) List<NodeView> children) {
}
