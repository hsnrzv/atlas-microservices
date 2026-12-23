package dev.myatlas.property.api;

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

import dev.myatlas.property.application.PropertyCandidateRequest;
import dev.myatlas.property.application.PropertyCandidateService;
import dev.myatlas.property.application.PropertyCandidateService.CandidateFilter;
import dev.myatlas.property.application.PropertyCandidateView;
import dev.myatlas.property.application.PropertyEvaluationView;
import dev.myatlas.property.domain.PropertyCandidateStage;
import dev.myatlas.shared.CurrentOwner;
import dev.myatlas.shared.web.ETags;
import dev.myatlas.shared.web.PageResponse;
import dev.myatlas.shared.web.RetryOnConcurrentWrite;

@RestController
@RetryOnConcurrentWrite
@RequestMapping("/api/v1/property/candidates")
@Tag(name = "Property")
class PropertyCandidateController {

	private final PropertyCandidateService candidates;

	private final CurrentOwner currentOwner;

	PropertyCandidateController(PropertyCandidateService candidates, CurrentOwner currentOwner) {
		this.candidates = candidates;
		this.currentOwner = currentOwner;
	}

	@GetMapping
	@Operation(operationId = "listPropertyCandidates",
			summary = "The owner's candidate properties (default sort: updatedAt desc)")
	PageResponse<PropertyCandidateView> list(@RequestParam(required = false) List<PropertyCandidateStage> stage,
			@RequestParam(required = false) UUID goalId, @RequestParam(required = false) Integer page,
			@RequestParam(required = false) Integer size, @RequestParam(required = false) List<String> sort) {
		return candidates.list(currentOwner.get(), new CandidateFilter(stage, goalId), page, size, sort);
	}

	@PostMapping
	@Operation(operationId = "createPropertyCandidate",
			summary = "Add a candidate property with the owner's own assumptions")
	ResponseEntity<PropertyCandidateView> create(@Valid @RequestBody PropertyCandidateRequest request) {
		PropertyCandidateView candidate = candidates.create(currentOwner.get(), request);
		return Locations.created(candidate.id(), candidate.version(), candidate);
	}

	@GetMapping("/{propertyCandidateId}")
	@Operation(operationId = "getPropertyCandidate", summary = "A candidate property")
	ResponseEntity<PropertyCandidateView> get(@PathVariable UUID propertyCandidateId) {
		PropertyCandidateView candidate = candidates.get(currentOwner.get(), propertyCandidateId);
		return Locations.ok(candidate.version(), candidate);
	}

	@PutMapping("/{propertyCandidateId}")
	@Operation(operationId = "replacePropertyCandidate", summary = "Replace a candidate property")
	ResponseEntity<PropertyCandidateView> replace(@PathVariable UUID propertyCandidateId,
			@RequestHeader(name = ETags.IF_MATCH, required = false) String ifMatch,
			@Valid @RequestBody PropertyCandidateRequest request) {
		PropertyCandidateView candidate = candidates.replace(currentOwner.get(), propertyCandidateId, ifMatch,
				request);
		return Locations.ok(candidate.version(), candidate);
	}

	@DeleteMapping("/{propertyCandidateId}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@Operation(operationId = "deletePropertyCandidate", summary = "Delete a candidate property")
	void delete(@PathVariable UUID propertyCandidateId,
			@RequestHeader(name = ETags.IF_MATCH, required = false) String ifMatch) {
		candidates.delete(currentOwner.get(), propertyCandidateId, ifMatch);
	}

	@GetMapping("/{propertyCandidateId}/evaluation")
	@Operation(operationId = "evaluatePropertyCandidate",
			summary = "A transparent, deterministic evaluation of the owner's assumptions (not advice, no tax)",
			description = "Uses financingOptionId, or by default the selected option, or none. Creates no finance data.")
	PropertyEvaluationView evaluate(@PathVariable UUID propertyCandidateId,
			@RequestParam(required = false) UUID financingOptionId) {
		return candidates.evaluate(currentOwner.get(), propertyCandidateId, financingOptionId);
	}

}
