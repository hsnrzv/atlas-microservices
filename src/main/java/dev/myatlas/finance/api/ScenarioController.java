package dev.myatlas.finance.api;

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

import dev.myatlas.finance.application.ScenarioRequest;
import dev.myatlas.finance.application.ScenarioService;
import dev.myatlas.finance.application.ScenarioView;
import dev.myatlas.shared.CurrentOwner;
import dev.myatlas.shared.web.ETags;
import dev.myatlas.shared.web.PageResponse;
import dev.myatlas.shared.web.RetryOnConcurrentWrite;

@RestController
@RetryOnConcurrentWrite
@RequestMapping("/api/v1/finance/scenarios")
@Tag(name = "Finance")
class ScenarioController {

	private final ScenarioService scenarios;

	private final CurrentOwner currentOwner;

	ScenarioController(ScenarioService scenarios, CurrentOwner currentOwner) {
		this.scenarios = scenarios;
		this.currentOwner = currentOwner;
	}

	@GetMapping
	@Operation(operationId = "listScenarios", summary = "The owner's projection scenarios (default sort: name)")
	PageResponse<ScenarioView> list(@RequestParam(required = false) Integer page,
			@RequestParam(required = false) Integer size, @RequestParam(required = false) List<String> sort) {
		return scenarios.list(currentOwner.get(), page, size, sort);
	}

	@PostMapping
	@Operation(operationId = "createScenario", summary = "Create a named selection of goal impacts")
	ResponseEntity<ScenarioView> create(@Valid @RequestBody ScenarioRequest request) {
		ScenarioView scenario = scenarios.create(currentOwner.get(), request);
		return Locations.created(scenario.id(), scenario.version(), scenario);
	}

	@GetMapping("/{scenarioId}")
	@Operation(operationId = "getScenario", summary = "A projection scenario")
	ResponseEntity<ScenarioView> get(@PathVariable UUID scenarioId) {
		ScenarioView scenario = scenarios.get(currentOwner.get(), scenarioId);
		return Locations.ok(scenario.version(), scenario);
	}

	@PutMapping("/{scenarioId}")
	@Operation(operationId = "replaceScenario", summary = "Replace name, assumption notes and selected impacts")
	ResponseEntity<ScenarioView> replace(@PathVariable UUID scenarioId,
			@RequestHeader(name = ETags.IF_MATCH, required = false) String ifMatch,
			@Valid @RequestBody ScenarioRequest request) {
		ScenarioView scenario = scenarios.replace(currentOwner.get(), scenarioId, ifMatch, request);
		return Locations.ok(scenario.version(), scenario);
	}

	@DeleteMapping("/{scenarioId}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@Operation(operationId = "deleteScenario", summary = "Delete a scenario; its impacts stay")
	void delete(@PathVariable UUID scenarioId, @RequestHeader(name = ETags.IF_MATCH, required = false) String ifMatch) {
		scenarios.delete(currentOwner.get(), scenarioId, ifMatch);
	}

}
