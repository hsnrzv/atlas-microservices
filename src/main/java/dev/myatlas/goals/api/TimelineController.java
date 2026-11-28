package dev.myatlas.goals.api;

import java.time.LocalDate;
import java.util.UUID;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import dev.myatlas.goals.NodeType;
import dev.myatlas.goals.application.GoalReadModels;
import dev.myatlas.goals.application.RewardOverviewView;
import dev.myatlas.goals.application.TimelineView;
import dev.myatlas.shared.CurrentOwner;

/** Journey Overview and Milestone Awards read models (API-CONTRACT §9.7, §9.7a). */
@RestController
@Tag(name = "Timeline and rewards")
class TimelineController {

	private final GoalReadModels readModels;

	private final CurrentOwner currentOwner;

	TimelineController(GoalReadModels readModels, CurrentOwner currentOwner) {
		this.readModels = readModels;
		this.currentOwner = currentOwner;
	}

	@GetMapping("/api/v1/timeline")
	@Operation(operationId = "getTimeline",
			summary = "Goals and nodes with their planned dates; from/to filter dated items only (FQ-14)")
	TimelineView timeline(
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
			@RequestParam(required = false) UUID goalId, @RequestParam(required = false) NodeType nodeType) {
		return readModels.timeline(currentOwner.get(), from, to, goalId, nodeType);
	}

	@GetMapping("/api/v1/rewards")
	@Operation(operationId = "getRewardOverview", summary = "The owner's rewards and achieved Waypoints (FQ-16)")
	RewardOverviewView rewards() {
		return readModels.rewards(currentOwner.get());
	}

}
