package dev.myatlas.capacity.api;

import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import dev.myatlas.capacity.application.PlanRequest;
import dev.myatlas.capacity.application.PlanService;
import dev.myatlas.capacity.application.PlanView;
import dev.myatlas.shared.CurrentOwner;
import dev.myatlas.shared.web.ETags;
import dev.myatlas.shared.web.RetryOnConcurrentWrite;

/** Time plans per goal (API-CONTRACT §9.9, BE-6.12). */
@RestController
@RetryOnConcurrentWrite
@RequestMapping("/api/v1/capacity/plans/{goalId}")
@Tag(name = "Capacity plans")
class PlanController {

	private final PlanService plans;

	private final CurrentOwner currentOwner;

	PlanController(PlanService plans, CurrentOwner currentOwner) {
		this.plans = plans;
		this.currentOwner = currentOwner;
	}

	@GetMapping
	@Operation(operationId = "getCapacityPlan",
			summary = "The goal's time plan (version 0 and empty before the first write)")
	ResponseEntity<PlanView> get(@PathVariable UUID goalId) {
		PlanView plan = plans.get(currentOwner.get(), goalId);
		return Locations.ok(plan.version(), plan);
	}

	@PutMapping
	@Operation(operationId = "replaceCapacityPlan", summary = "Replace all entries of the goal's time plan")
	ResponseEntity<PlanView> replace(@PathVariable UUID goalId,
			@RequestHeader(name = ETags.IF_MATCH, required = false) String ifMatch,
			@Valid @RequestBody PlanRequest request) {
		PlanView plan = plans.replace(currentOwner.get(), goalId, ifMatch, request);
		return Locations.ok(plan.version(), plan);
	}

}
