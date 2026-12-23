package dev.myatlas.hobbies.api;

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

import dev.myatlas.hobbies.application.HobbyLevelAssessmentRequest;
import dev.myatlas.hobbies.application.HobbyRequest;
import dev.myatlas.hobbies.application.HobbyService;
import dev.myatlas.hobbies.application.HobbyService.HobbyFilter;
import dev.myatlas.hobbies.application.HobbyView;
import dev.myatlas.hobbies.domain.HobbyStatus;
import dev.myatlas.shared.CurrentOwner;
import dev.myatlas.shared.web.ETags;
import dev.myatlas.shared.web.PageResponse;
import dev.myatlas.shared.web.RetryOnConcurrentWrite;

@RestController
@RetryOnConcurrentWrite
@RequestMapping("/api/v1/hobbies")
@Tag(name = "Hobbies")
class HobbyController {

	private final HobbyService hobbies;

	private final CurrentOwner currentOwner;

	HobbyController(HobbyService hobbies, CurrentOwner currentOwner) {
		this.hobbies = hobbies;
		this.currentOwner = currentOwner;
	}

	@GetMapping
	@Operation(operationId = "listHobbies", summary = "The owner's hobbies (default sort: priority, then name)")
	PageResponse<HobbyView> list(@RequestParam(required = false) List<HobbyStatus> status,
			@RequestParam(required = false) UUID goalId, @RequestParam(required = false) Integer page,
			@RequestParam(required = false) Integer size, @RequestParam(required = false) List<String> sort) {
		return hobbies.list(currentOwner.get(), new HobbyFilter(status, goalId), page, size, sort);
	}

	@PostMapping
	@Operation(operationId = "createHobby",
			summary = "Track a hobby with priority, status, desired outcome, target level and cadence")
	ResponseEntity<HobbyView> create(@Valid @RequestBody HobbyRequest request) {
		HobbyView hobby = hobbies.create(currentOwner.get(), request);
		return Locations.created(hobby.id(), hobby.version(), hobby);
	}

	@GetMapping("/{hobbyId}")
	@Operation(operationId = "getHobby", summary = "A hobby")
	ResponseEntity<HobbyView> get(@PathVariable UUID hobbyId) {
		HobbyView hobby = hobbies.get(currentOwner.get(), hobbyId);
		return Locations.ok(hobby.version(), hobby);
	}

	@PutMapping("/{hobbyId}")
	@Operation(operationId = "replaceHobby", summary = "Replace a hobby; its assessments and sessions stay")
	ResponseEntity<HobbyView> replace(@PathVariable UUID hobbyId,
			@RequestHeader(name = ETags.IF_MATCH, required = false) String ifMatch,
			@Valid @RequestBody HobbyRequest request) {
		HobbyView hobby = hobbies.replace(currentOwner.get(), hobbyId, ifMatch, request);
		return Locations.ok(hobby.version(), hobby);
	}

	@DeleteMapping("/{hobbyId}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@Operation(operationId = "deleteHobby", summary = "Delete a hobby with its assessments and practice sessions")
	void delete(@PathVariable UUID hobbyId, @RequestHeader(name = ETags.IF_MATCH, required = false) String ifMatch) {
		hobbies.delete(currentOwner.get(), hobbyId, ifMatch);
	}

	@PostMapping("/{hobbyId}/assessments")
	@Operation(operationId = "assessHobby", summary = "Record a dated self-assessment of the level (1-5)",
			description = "Returns the hobby with its new current level and ETag.")
	ResponseEntity<HobbyView> assess(@PathVariable UUID hobbyId,
			@Valid @RequestBody HobbyLevelAssessmentRequest request) {
		HobbyView hobby = hobbies.assess(currentOwner.get(), hobbyId, request);
		return Locations.ok(hobby.version(), hobby);
	}

	@DeleteMapping("/{hobbyId}/assessments/{hobbyAssessmentId}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@Operation(operationId = "deleteHobbyAssessment", summary = "Remove a self-assessment",
			description = "Requires the hobby's If-Match.")
	void deleteAssessment(@PathVariable UUID hobbyId, @PathVariable UUID hobbyAssessmentId,
			@RequestHeader(name = ETags.IF_MATCH, required = false) String ifMatch) {
		hobbies.deleteAssessment(currentOwner.get(), hobbyId, hobbyAssessmentId, ifMatch);
	}

}
