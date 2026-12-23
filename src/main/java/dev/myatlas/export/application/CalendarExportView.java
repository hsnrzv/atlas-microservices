package dev.myatlas.export.application;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;

import dev.myatlas.goals.GoalReward;
import dev.myatlas.goals.NodeType;
import dev.myatlas.ikigai.IkigaiAreaKey;
import dev.myatlas.shared.time.PlannedDate;

/**
 * {@code GET /api/v1/exports/calendar} (project-instruction §14.2): one page per month of the range, each with the
 * deadlines that fall in it. Only goal target dates and the selected node types (Waypoints by default) are included,
 * never cancelled or skipped nodes.
 */
@Schema(name = "CalendarExport")
public record CalendarExportView(@Schema(requiredMode = RequiredMode.REQUIRED) ExportContextView context,
		@Schema(requiredMode = RequiredMode.REQUIRED, description = "The included date range") LocalDate from,
		@Schema(requiredMode = RequiredMode.REQUIRED) LocalDate to,
		@Schema(requiredMode = RequiredMode.REQUIRED) List<NodeType> nodeTypes,
		@Schema(requiredMode = RequiredMode.REQUIRED) boolean includeRewards,
		@Schema(requiredMode = RequiredMode.REQUIRED,
				description = "Every month of the range in order, also months without deadlines (one page each)") List<Month> months) {

	/** A month page. */
	@Schema(name = "CalendarExportMonth")
	public record Month(
			@Schema(requiredMode = RequiredMode.REQUIRED, example = "2027-03", pattern = "^\\d{4}-\\d{2}$") String month,
			@Schema(requiredMode = RequiredMode.REQUIRED,
					description = "Day entries by day, then month-level entries; in plan and tree order") List<Entry> entries) {
	}

	/**
	 * A goal target date ({@code nodeId}/{@code nodeType} {@code null}) or a node due date. A date with a
	 * {@code MONTH}, {@code QUARTER} or {@code YEAR} precision is a deadline at the end of its period: it is in the
	 * period's last month, without a {@code day}.
	 */
	@Schema(name = "CalendarExportEntry")
	public record Entry(@Schema(requiredMode = RequiredMode.REQUIRED) UUID goalId,
			@Schema(requiredMode = RequiredMode.REQUIRED) String goalTitle,
			@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) UUID nodeId,
			@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) NodeType nodeType,
			@Schema(requiredMode = RequiredMode.REQUIRED) String title,
			@Schema(requiredMode = RequiredMode.REQUIRED,
					description = "GoalStatus for goal targets, NodeStatus for nodes",
					allowableValues = { "DRAFT", "ACTIVE", "PAUSED", "COMPLETED", "ARCHIVED", "NOT_STARTED",
							"IN_PROGRESS" }) String status,
			@Schema(requiredMode = RequiredMode.REQUIRED, description = "The goal's primary Life Dimension") IkigaiAreaKey areaKey,
			@Schema(requiredMode = RequiredMode.REQUIRED) PlannedDate date,
			@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true, example = "14",
					description = "Day of the month for DAY and APPROXIMATE dates; null for month-level entries") Integer day,
			@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true,
					description = "null unless includeRewards, or without a reward") GoalReward reward) {
	}

}
