package dev.myatlas.goals.api;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import dev.myatlas.goals.GoalStatus;
import dev.myatlas.goals.application.GoalCommands;
import dev.myatlas.goals.application.GoalCreateRequest;
import dev.myatlas.goals.application.GoalPatch;
import dev.myatlas.goals.application.GoalService;
import dev.myatlas.goals.application.GoalSummaryView;
import dev.myatlas.goals.application.GoalView;
import dev.myatlas.goals.application.HistoryEntryView;
import dev.myatlas.goals.application.ProgressExplanationView;
import dev.myatlas.ikigai.IkigaiAreaKey;
import dev.myatlas.shared.CurrentOwner;
import dev.myatlas.shared.idempotency.IdempotencyExecutor;
import dev.myatlas.shared.idempotency.IdempotentResult;
import dev.myatlas.shared.web.ETags;
import dev.myatlas.shared.web.PageResponse;
import dev.myatlas.shared.web.RetryOnConcurrentWrite;

/** Goals (API-CONTRACT §9.5). */
@RestController
@RetryOnConcurrentWrite
@RequestMapping("/api/v1/goals")
@Tag(name = "Goals")
class GoalController {

	private final GoalService goals;

	private final GoalCommands commands;

	private final CurrentOwner currentOwner;

	GoalController(GoalService goals, GoalCommands commands, CurrentOwner currentOwner) {
		this.goals = goals;
		this.commands = commands;
		this.currentOwner = currentOwner;
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	@Operation(operationId = "createGoal", summary = "Create a goal (only the title and the primary Life Dimension are required)")
	ResponseEntity<GoalView> create(@RequestHeader(name = IdempotencyExecutor.HEADER, required = false) UUID key,
			@Valid @RequestBody GoalCreateRequest request) {
		IdempotentResult<GoalView> result = commands.createGoal(currentOwner.get(), key, request);
		GoalView goal = result.body();
		return Locations.created(goal.id(), goal.version(), goal);
	}

	@GetMapping
	@Operation(operationId = "listGoals",
			summary = "The owner's goals; archived goals only with status=ARCHIVED (FQ-8)")
	PageResponse<GoalSummaryView> list(@RequestParam(required = false) List<GoalStatus> status,
			@RequestParam(required = false) IkigaiAreaKey area, @RequestParam(required = false) String q,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate targetFrom,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate targetTo,
			@RequestParam(required = false) Integer page, @RequestParam(required = false) Integer size,
			@RequestParam(required = false) List<String> sort) {
		return goals.list(currentOwner.get(), new GoalService.GoalFilter(status, area, q, targetFrom, targetTo), page,
				size, sort);
	}

	@GetMapping("/{goalId}")
	@Operation(operationId = "getGoal", summary = "A goal with its progress summary")
	ResponseEntity<GoalView> get(@PathVariable UUID goalId) {
		GoalView goal = goals.get(currentOwner.get(), goalId);
		return Locations.ok(goal.version(), goal);
	}

	@PatchMapping(path = "/{goalId}", consumes = { "application/merge-patch+json", "application/json" })
	@Operation(operationId = "patchGoal", summary = "Partial update (merge patch); status DRAFT, ACTIVE or PAUSED")
	ResponseEntity<GoalView> patch(@PathVariable UUID goalId,
			@RequestHeader(name = ETags.IF_MATCH, required = false) String ifMatch,
			@Valid @RequestBody GoalPatch patch) {
		GoalView goal = goals.patch(currentOwner.get(), goalId, ifMatch, patch);
		return Locations.ok(goal.version(), goal);
	}

	@PostMapping("/{goalId}/archive")
	@Operation(operationId = "archiveGoal", summary = "Archive a goal (history preserved; idempotent)")
	ResponseEntity<GoalView> archive(@PathVariable UUID goalId,
			@RequestHeader(name = ETags.IF_MATCH, required = false) String ifMatch) {
		GoalView goal = goals.archive(currentOwner.get(), goalId, ifMatch);
		return Locations.ok(goal.version(), goal);
	}

	@PostMapping("/{goalId}/restore")
	@Operation(operationId = "restoreGoal", summary = "Restore an archived goal to its previous status")
	ResponseEntity<GoalView> restore(@PathVariable UUID goalId,
			@RequestHeader(name = ETags.IF_MATCH, required = false) String ifMatch) {
		GoalView goal = goals.restore(currentOwner.get(), goalId, ifMatch);
		return Locations.ok(goal.version(), goal);
	}

	@DeleteMapping("/{goalId}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@Operation(operationId = "deleteGoal", summary = "Permanently delete a goal with its nodes, notes and rewards")
	void delete(@PathVariable UUID goalId, @RequestHeader(name = ETags.IF_MATCH, required = false) String ifMatch) {
		goals.delete(currentOwner.get(), goalId, ifMatch);
	}

	@GetMapping("/{goalId}/progress")
	@Operation(operationId = "getGoalProgress", summary = "How the goal's progress is calculated")
	ProgressExplanationView progress(@PathVariable UUID goalId) {
		return goals.progress(currentOwner.get(), goalId);
	}

	@GetMapping("/{goalId}/history")
	@Operation(operationId = "getGoalHistory", summary = "The goal's change log, newest first")
	PageResponse<HistoryEntryView> history(@PathVariable UUID goalId, @RequestParam(required = false) Integer page,
			@RequestParam(required = false) Integer size) {
		return goals.history(currentOwner.get(), goalId, page, size);
	}

}
