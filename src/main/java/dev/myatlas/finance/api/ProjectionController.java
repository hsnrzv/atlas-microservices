package dev.myatlas.finance.api;

import java.util.UUID;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;

import dev.myatlas.finance.application.ProjectionService;
import dev.myatlas.finance.application.ProjectionView;
import dev.myatlas.shared.CurrentOwner;

@RestController
@RequestMapping("/api/v1/finance/projections")
@Tag(name = "Finance")
class ProjectionController {

	private final ProjectionService projections;

	private final CurrentOwner currentOwner;

	ProjectionController(ProjectionService projections, CurrentOwner currentOwner) {
		this.projections = projections;
		this.currentOwner = currentOwner;
	}

	@GetMapping
	@Operation(operationId = "getProjection", summary = "Deterministic monthly cash-flow projection per currency",
			description = "Baseline plus COMMITTED impacts, plus the scenario's selected impacts when scenarioId is "
					+ "given. Lists every input with its monthly amounts or exclusion reason, and the assumptions.")
	ProjectionView get(@RequestParam(required = false) UUID scenarioId,
			@Parameter(description = "First month, YYYY-MM (default: the current month)", example = "2027-01")
			@RequestParam(required = false) String from,
			@Parameter(description = "1 to 120, default 12") @RequestParam(required = false) Integer months) {
		return projections.project(currentOwner.get(), scenarioId, from, months);
	}

}
