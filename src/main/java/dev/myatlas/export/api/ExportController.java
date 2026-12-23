package dev.myatlas.export.api;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;

import dev.myatlas.export.application.CalendarExportView;
import dev.myatlas.export.application.DetailLevel;
import dev.myatlas.export.application.ExportOptions;
import dev.myatlas.export.application.ExportService;
import dev.myatlas.export.application.RoadmapExportView;
import dev.myatlas.goals.NodeType;
import dev.myatlas.ikigai.IkigaiAreaKey;
import dev.myatlas.shared.CurrentOwner;

/** Export data for the roadmap and calendar renderers on the device (API-CONTRACT §9.10, Phase 7). */
@RestController
@Tag(name = "Exports")
class ExportController {

	private final ExportService exports;

	private final CurrentOwner currentOwner;

	ExportController(ExportService exports, CurrentOwner currentOwner) {
		this.exports = exports;
		this.currentOwner = currentOwner;
	}

	@GetMapping("/api/v1/exports/roadmap")
	@Operation(operationId = "getRoadmapExport",
			summary = "Presentation-ready roadmap data for the wallpaper and printable roadmap (§14.1); notes, "
					+ "financial impacts and rewards only on request")
	RoadmapExportView roadmap(
			@Parameter(description = "Selected goals, repeatable; also archived ones. Default: every non-archived "
					+ "goal") @RequestParam(name = "goalId", required = false) List<UUID> goalIds,
			@Parameter(description = "Selected Life Dimensions (primary or secondary), repeatable") @RequestParam(
					name = "areaKey", required = false) List<IkigaiAreaKey> areaKeys,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
			@Parameter(description = "Default KEY_MILESTONES") @RequestParam(required = false) DetailLevel detailLevel,
			@RequestParam(defaultValue = "false") boolean includeRewards,
			@Parameter(description = "Private notes on the goals, their exported nodes and financial impacts") @RequestParam(
					defaultValue = "false") boolean includeNotes,
			@RequestParam(defaultValue = "false") boolean includeFinancialImpacts) {
		return exports.roadmap(currentOwner.get(), new ExportOptions.Roadmap(goalIds, areaKeys, from, to, detailLevel,
				includeRewards, includeNotes, includeFinancialImpacts));
	}

	@GetMapping("/api/v1/exports/calendar")
	@Operation(operationId = "getCalendarExport",
			summary = "Key deadlines per month for the calendar PDF (§14.2); 12 months from the current month by "
					+ "default, at most 60")
	CalendarExportView calendar(
			@Parameter(description = "Selected goals, repeatable; also archived ones. Default: every non-archived "
					+ "goal") @RequestParam(name = "goalId", required = false) List<UUID> goalIds,
			@Parameter(description = "Selected Life Dimensions (primary or secondary), repeatable") @RequestParam(
					name = "areaKey", required = false) List<IkigaiAreaKey> areaKeys,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
			@Parameter(description = "Node types besides goal target dates, repeatable. Default: MILESTONE and "
					+ "CHECKPOINT") @RequestParam(name = "nodeType", required = false) List<NodeType> nodeTypes,
			@RequestParam(defaultValue = "false") boolean includeRewards) {
		return exports.calendar(currentOwner.get(),
				new ExportOptions.Calendar(goalIds, areaKeys, from, to, nodeTypes, includeRewards));
	}

}
