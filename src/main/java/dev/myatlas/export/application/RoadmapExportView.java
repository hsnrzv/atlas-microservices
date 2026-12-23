package dev.myatlas.export.application;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;

import dev.myatlas.finance.GoalImpactSummary;
import dev.myatlas.goals.AvailabilityState;
import dev.myatlas.goals.GoalReward;
import dev.myatlas.goals.GoalStatus;
import dev.myatlas.goals.NodeStatus;
import dev.myatlas.goals.NodeType;
import dev.myatlas.goals.NoteFormat;
import dev.myatlas.goals.Progress;
import dev.myatlas.ikigai.IkigaiAreaKey;
import dev.myatlas.shared.time.PlannedDate;

/**
 * {@code GET /api/v1/exports/roadmap} (project-instruction §14.1, §14.3 {@code RoadmapExportModel}): the selected goals
 * in plan order with the nodes of the detail level, for the wallpaper and printable roadmap. Rewards, notes and
 * financial impacts are {@code null} unless requested.
 */
@Schema(name = "RoadmapExport")
public record RoadmapExportView(@Schema(requiredMode = RequiredMode.REQUIRED) ExportContextView context,
		@Schema(requiredMode = RequiredMode.REQUIRED) DetailLevel detailLevel,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true, description = "As requested") LocalDate from,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true, description = "As requested") LocalDate to,
		@Schema(requiredMode = RequiredMode.REQUIRED) boolean includeRewards,
		@Schema(requiredMode = RequiredMode.REQUIRED) boolean includeNotes,
		@Schema(requiredMode = RequiredMode.REQUIRED) boolean includeFinancialImpacts,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true,
				description = "The earliest and latest day of the exported goal and node dates, for the time axis; "
						+ "null if nothing is dated") DateSpan dateSpan,
		@Schema(requiredMode = RequiredMode.REQUIRED) List<Goal> goals) {

	/** A closed range of days. */
	@Schema(name = "ExportDateSpan")
	public record DateSpan(@Schema(requiredMode = RequiredMode.REQUIRED) LocalDate from,
			@Schema(requiredMode = RequiredMode.REQUIRED) LocalDate to) {
	}

	/** An exported goal. */
	@Schema(name = "RoadmapExportGoal")
	public record Goal(@Schema(requiredMode = RequiredMode.REQUIRED) UUID id,
			@Schema(requiredMode = RequiredMode.REQUIRED) String title,
			@Schema(requiredMode = RequiredMode.REQUIRED) GoalStatus status,
			@Schema(requiredMode = RequiredMode.REQUIRED) IkigaiAreaKey primaryAreaKey,
			@Schema(requiredMode = RequiredMode.REQUIRED) List<IkigaiAreaKey> secondaryAreaKeys,
			@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) PlannedDate targetDate,
			@Schema(requiredMode = RequiredMode.REQUIRED) Progress progress,
			@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true,
					description = "null unless includeRewards, or without a reward") GoalReward reward,
			@Schema(requiredMode = RequiredMode.REQUIRED, description = "In tree order") List<Node> nodes,
			@Schema(requiredMode = RequiredMode.REQUIRED,
					description = "Nodes left out by the detail level, the date range or because they are "
							+ "CANCELLED or SKIPPED; for page-fit hints") int omittedNodeCount,
			@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true,
					description = "null unless includeNotes; notes on the goal and its exported nodes, oldest first") List<Note> notes,
			@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true,
					description = "null unless includeFinancialImpacts; by effective date. Their notes are null "
							+ "unless includeNotes") List<GoalImpactSummary> financialImpacts) {
	}

	/** An exported node; {@code parentId} and {@code depth} refer to the exported nodes only. */
	@Schema(name = "RoadmapExportNode")
	public record Node(@Schema(requiredMode = RequiredMode.REQUIRED) UUID id,
			@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true,
					description = "The nearest exported ancestor; null at the top") UUID parentId,
			@Schema(requiredMode = RequiredMode.REQUIRED, description = "1 at the top") int depth,
			@Schema(requiredMode = RequiredMode.REQUIRED) NodeType nodeType,
			@Schema(requiredMode = RequiredMode.REQUIRED) String title,
			@Schema(requiredMode = RequiredMode.REQUIRED) NodeStatus status,
			@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) PlannedDate dueDate,
			@Schema(requiredMode = RequiredMode.REQUIRED) AvailabilityState availability,
			@Schema(requiredMode = RequiredMode.REQUIRED) Progress progress,
			@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true,
					description = "null unless includeRewards, or without a reward") GoalReward reward,
			@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) Instant completedAt) {
	}

	/** A note on the goal ({@code nodeId} {@code null}) or an exported node; Markdown is raw. */
	@Schema(name = "RoadmapExportNote")
	public record Note(@Schema(requiredMode = RequiredMode.REQUIRED) UUID id,
			@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) UUID nodeId,
			@Schema(requiredMode = RequiredMode.REQUIRED) String body,
			@Schema(requiredMode = RequiredMode.REQUIRED) NoteFormat format,
			@Schema(requiredMode = RequiredMode.REQUIRED) Instant createdAt) {
	}

}
