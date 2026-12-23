package dev.myatlas.fitness.api;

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

import dev.myatlas.fitness.application.FitnessMetricRequest;
import dev.myatlas.fitness.application.FitnessMetricService;
import dev.myatlas.fitness.application.FitnessMetricService.MetricFilter;
import dev.myatlas.fitness.application.FitnessMetricView;
import dev.myatlas.fitness.domain.FitnessMetricKind;
import dev.myatlas.shared.CurrentOwner;
import dev.myatlas.shared.web.ETags;
import dev.myatlas.shared.web.PageResponse;
import dev.myatlas.shared.web.RetryOnConcurrentWrite;

@RestController
@RetryOnConcurrentWrite
@RequestMapping("/api/v1/fitness/metrics")
@Tag(name = "Fitness")
class FitnessMetricController {

	private final FitnessMetricService metrics;

	private final CurrentOwner currentOwner;

	FitnessMetricController(FitnessMetricService metrics, CurrentOwner currentOwner) {
		this.metrics = metrics;
		this.currentOwner = currentOwner;
	}

	@GetMapping
	@Operation(operationId = "listFitnessMetrics", summary = "The owner's fitness metrics (default sort: name)")
	PageResponse<FitnessMetricView> list(@RequestParam(required = false) List<FitnessMetricKind> kind,
			@RequestParam(required = false) UUID goalId, @RequestParam(required = false) Integer page,
			@RequestParam(required = false) Integer size, @RequestParam(required = false) List<String> sort) {
		return metrics.list(currentOwner.get(), new MetricFilter(kind, goalId), page, size, sort);
	}

	@PostMapping
	@Operation(operationId = "createFitnessMetric", summary = "Track a metric with a unit, direction and target")
	ResponseEntity<FitnessMetricView> create(@Valid @RequestBody FitnessMetricRequest request) {
		FitnessMetricView metric = metrics.create(currentOwner.get(), request);
		return Locations.created(metric.id(), metric.version(), metric);
	}

	@GetMapping("/{fitnessMetricId}")
	@Operation(operationId = "getFitnessMetric", summary = "A metric with its derived progress")
	ResponseEntity<FitnessMetricView> get(@PathVariable UUID fitnessMetricId) {
		FitnessMetricView metric = metrics.get(currentOwner.get(), fitnessMetricId);
		return Locations.ok(metric.version(), metric);
	}

	@PutMapping("/{fitnessMetricId}")
	@Operation(operationId = "replaceFitnessMetric", summary = "Replace a metric; its entries stay",
			description = "The unit cannot change once the metric has entries.")
	ResponseEntity<FitnessMetricView> replace(@PathVariable UUID fitnessMetricId,
			@RequestHeader(name = ETags.IF_MATCH, required = false) String ifMatch,
			@Valid @RequestBody FitnessMetricRequest request) {
		FitnessMetricView metric = metrics.replace(currentOwner.get(), fitnessMetricId, ifMatch, request);
		return Locations.ok(metric.version(), metric);
	}

	@DeleteMapping("/{fitnessMetricId}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@Operation(operationId = "deleteFitnessMetric", summary = "Delete a metric with its entries")
	void delete(@PathVariable UUID fitnessMetricId,
			@RequestHeader(name = ETags.IF_MATCH, required = false) String ifMatch) {
		metrics.delete(currentOwner.get(), fitnessMetricId, ifMatch);
	}

}
