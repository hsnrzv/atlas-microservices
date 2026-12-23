package dev.myatlas.relationship.api;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import dev.myatlas.relationship.application.LivingPlanRequest;
import dev.myatlas.relationship.application.LivingPlanService;
import dev.myatlas.relationship.application.LivingPlanService.PlanFilter;
import dev.myatlas.relationship.application.LivingPlanView;
import dev.myatlas.relationship.application.PlanImpactService;
import dev.myatlas.relationship.application.PlanImpactView;
import dev.myatlas.relationship.domain.LivingPlanStatus;
import dev.myatlas.shared.CurrentOwner;
import dev.myatlas.shared.web.ETags;
import dev.myatlas.shared.web.PageResponse;
import dev.myatlas.shared.web.RetryOnConcurrentWrite;

@RestController
@RetryOnConcurrentWrite
@RequestMapping("/api/v1/relationship/living-plans")
@Tag(name = "Relationship")
class LivingPlanController {

	private final LivingPlanService plans;

	private final PlanImpactService impacts;

	private final CurrentOwner currentOwner;

	LivingPlanController(LivingPlanService plans, PlanImpactService impacts, CurrentOwner currentOwner) {
		this.plans = plans;
		this.impacts = impacts;
		this.currentOwner = currentOwner;
	}

	@GetMapping
	@Operation(operationId = "listRelationshipLivingPlans",
			summary = "The owner's living plans (default sort: updatedAt desc)")
	PageResponse<LivingPlanView> list(@RequestParam(required = false) List<LivingPlanStatus> status,
			@RequestParam(required = false) UUID goalId, @RequestParam(required = false) Integer page,
			@RequestParam(required = false) Integer size, @RequestParam(required = false) List<String> sort) {
		return plans.list(currentOwner.get(), new PlanFilter(status, goalId), page, size, sort);
	}

	@PostMapping
	@Operation(operationId = "createRelationshipLivingPlan",
			summary = "Plan a change of living arrangement with its requirements")
	ResponseEntity<LivingPlanView> create(@Valid @RequestBody LivingPlanRequest request) {
		LivingPlanView plan = plans.create(currentOwner.get(), request);
		return Locations.created(plan.id(), plan.version(), plan);
	}

	@GetMapping("/{livingPlanId}")
	@Operation(operationId = "getRelationshipLivingPlan", summary = "A living plan with its requirements")
	ResponseEntity<LivingPlanView> get(@PathVariable UUID livingPlanId) {
		LivingPlanView plan = plans.get(currentOwner.get(), livingPlanId);
		return Locations.ok(plan.version(), plan);
	}

	@PutMapping("/{livingPlanId}")
	@Operation(operationId = "replaceRelationshipLivingPlan",
			summary = "Replace a living plan and all its requirements")
	ResponseEntity<LivingPlanView> replace(@PathVariable UUID livingPlanId,
			@RequestHeader(name = ETags.IF_MATCH, required = false) String ifMatch,
			@Valid @RequestBody LivingPlanRequest request) {
		LivingPlanView plan = plans.replace(currentOwner.get(), livingPlanId, ifMatch, request);
		return Locations.ok(plan.version(), plan);
	}

	@DeleteMapping("/{livingPlanId}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@Operation(operationId = "deleteRelationshipLivingPlan", summary = "Delete a living plan and its requirements")
	void delete(@PathVariable UUID livingPlanId,
			@RequestHeader(name = ETags.IF_MATCH, required = false) String ifMatch) {
		plans.delete(currentOwner.get(), livingPlanId, ifMatch);
	}

	@GetMapping("/{livingPlanId}/impacts")
	@Operation(operationId = "listRelationshipLivingPlanImpacts",
			summary = "The finance impacts of the plan's goal, read only (empty without a goal)")
	List<PlanImpactView> impacts(@PathVariable UUID livingPlanId) {
		return impacts.impacts(currentOwner.get(), livingPlanId);
	}

}
