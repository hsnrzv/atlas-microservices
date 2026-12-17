package dev.myatlas.finance.api;

import java.util.List;
import java.util.UUID;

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

import dev.myatlas.finance.ImpactCategory;
import dev.myatlas.finance.ImpactState;
import dev.myatlas.finance.application.FinanceCommands;
import dev.myatlas.finance.application.GoalImpactCreateRequest;
import dev.myatlas.finance.application.GoalImpactPatch;
import dev.myatlas.finance.application.GoalImpactView;
import dev.myatlas.finance.application.ImpactService;
import dev.myatlas.finance.application.RealizeImpactRequest;
import dev.myatlas.shared.CurrentOwner;
import dev.myatlas.shared.idempotency.IdempotencyExecutor;
import dev.myatlas.shared.web.ETags;
import dev.myatlas.shared.web.PageResponse;
import dev.myatlas.shared.web.RetryOnConcurrentWrite;

@RestController
@RetryOnConcurrentWrite
@RequestMapping("/api/v1/finance/goal-impacts")
@Tag(name = "Finance")
class GoalImpactController {

	private final ImpactService impacts;

	private final FinanceCommands commands;

	private final CurrentOwner currentOwner;

	GoalImpactController(ImpactService impacts, FinanceCommands commands, CurrentOwner currentOwner) {
		this.impacts = impacts;
		this.commands = commands;
		this.currentOwner = currentOwner;
	}

	@PostMapping
	@Operation(operationId = "createGoalImpact", summary = "Add a planned financial impact to a goal",
			description = "Requires an Idempotency-Key. Never changes the actual baseline.")
	ResponseEntity<GoalImpactView> create(
			@RequestHeader(name = IdempotencyExecutor.HEADER, required = false) UUID key,
			@Valid @RequestBody GoalImpactCreateRequest request) {
		GoalImpactView impact = commands.createImpact(currentOwner.get(), key, request).body();
		return Locations.created(impact.id(), impact.version(), impact);
	}

	@GetMapping
	@Operation(operationId = "listGoalImpacts", summary = "The owner's goal impacts")
	PageResponse<GoalImpactView> list(@RequestParam(required = false) UUID goalId,
			@RequestParam(required = false) List<ImpactState> state,
			@RequestParam(required = false) List<ImpactCategory> category,
			@RequestParam(required = false) Integer page, @RequestParam(required = false) Integer size,
			@RequestParam(required = false) List<String> sort) {
		return impacts.list(currentOwner.get(), new ImpactService.ImpactFilter(goalId, state, category), page, size,
				sort);
	}

	@GetMapping("/{impactId}")
	@Operation(operationId = "getGoalImpact", summary = "A goal impact")
	ResponseEntity<GoalImpactView> get(@PathVariable UUID impactId) {
		GoalImpactView impact = impacts.get(currentOwner.get(), impactId);
		return Locations.ok(impact.version(), impact);
	}

	@PatchMapping(path = "/{impactId}", consumes = { "application/merge-patch+json", "application/json" })
	@Operation(operationId = "patchGoalImpact", summary = "Partial update (merge patch) of a non-realised impact")
	ResponseEntity<GoalImpactView> patch(@PathVariable UUID impactId,
			@RequestHeader(name = ETags.IF_MATCH, required = false) String ifMatch,
			@Valid @RequestBody GoalImpactPatch patch) {
		GoalImpactView impact = impacts.patch(currentOwner.get(), impactId, ifMatch, patch);
		return Locations.ok(impact.version(), impact);
	}

	@PostMapping("/{impactId}/realize")
	@Operation(operationId = "realizeGoalImpact", summary = "Realise an impact into the actual baseline",
			description = "Requires an Idempotency-Key and If-Match. Creates the matching baseline item (or links "
					+ "baselineItemId) with originImpactId, so the impact is never counted twice; one-time costs and "
					+ "liabilities have none. Changes the baseline's version.")
	ResponseEntity<GoalImpactView> realize(@PathVariable UUID impactId,
			@RequestHeader(name = ETags.IF_MATCH, required = false) String ifMatch,
			@RequestHeader(name = IdempotencyExecutor.HEADER, required = false) UUID key,
			@RequestBody(required = false) RealizeImpactRequest request) {
		GoalImpactView impact = commands.realizeImpact(currentOwner.get(), impactId, ifMatch, key, request).body();
		return Locations.ok(impact.version(), impact);
	}

	@DeleteMapping("/{impactId}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@Operation(operationId = "deleteGoalImpact",
			summary = "Remove an impact; a realised impact's baseline item stays (only the link is cleared)")
	void delete(@PathVariable UUID impactId, @RequestHeader(name = ETags.IF_MATCH, required = false) String ifMatch) {
		impacts.delete(currentOwner.get(), impactId, ifMatch);
	}

}
