package dev.myatlas.goals.application;

import java.util.List;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;

import dev.myatlas.goals.NodeType;
import dev.myatlas.goals.Progress;
import dev.myatlas.ikigai.IkigaiAreaKey;
import dev.myatlas.shared.time.PlannedDate;

/** Journey Overview (API-CONTRACT §9.7): dated items in date order, then undated items in plan order (FQ-14). */
@Schema(name = "Timeline")
public record TimelineView(@Schema(requiredMode = RequiredMode.REQUIRED) List<Item> items) {

	/**
	 * A goal ({@code nodeId}/{@code nodeType} {@code null}, goal status, target date) or a node (node status, due
	 * date).
	 */
	@Schema(name = "TimelineItem")
	public record Item(@Schema(requiredMode = RequiredMode.REQUIRED) UUID goalId,
			@Schema(requiredMode = RequiredMode.REQUIRED) String goalTitle,
			@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) UUID nodeId,
			@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) UUID parentId,
			@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) NodeType nodeType,
			@Schema(requiredMode = RequiredMode.REQUIRED) String title,
			@Schema(requiredMode = RequiredMode.REQUIRED,
					description = "GoalStatus for goal items, NodeStatus for node items",
					allowableValues = { "DRAFT", "ACTIVE", "PAUSED", "ARCHIVED", "NOT_STARTED", "IN_PROGRESS",
							"COMPLETED", "SKIPPED", "CANCELLED" }) String status,
			@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) IkigaiAreaKey areaKey,
			@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) PlannedDate date,
			@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) Progress progress) {
	}

}
