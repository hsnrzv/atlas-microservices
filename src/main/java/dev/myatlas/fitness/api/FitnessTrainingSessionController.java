package dev.myatlas.fitness.api;

import java.time.LocalDate;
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

import dev.myatlas.fitness.application.FitnessTrainingSessionRequest;
import dev.myatlas.fitness.application.FitnessTrainingSessionService;
import dev.myatlas.fitness.application.FitnessTrainingSessionService.SessionFilter;
import dev.myatlas.fitness.application.FitnessTrainingSessionView;
import dev.myatlas.fitness.domain.FitnessTrainingKind;
import dev.myatlas.shared.CurrentOwner;
import dev.myatlas.shared.web.ETags;
import dev.myatlas.shared.web.PageResponse;
import dev.myatlas.shared.web.RetryOnConcurrentWrite;

@RestController
@RetryOnConcurrentWrite
@RequestMapping("/api/v1/fitness/sessions")
@Tag(name = "Fitness")
class FitnessTrainingSessionController {

	private final FitnessTrainingSessionService sessions;

	private final CurrentOwner currentOwner;

	FitnessTrainingSessionController(FitnessTrainingSessionService sessions, CurrentOwner currentOwner) {
		this.sessions = sessions;
		this.currentOwner = currentOwner;
	}

	@GetMapping
	@Operation(operationId = "listFitnessTrainingSessions",
			summary = "The owner's training sessions (default sort: occurredOn desc, createdAt desc)")
	PageResponse<FitnessTrainingSessionView> list(@RequestParam(required = false) LocalDate from,
			@RequestParam(required = false) LocalDate to,
			@RequestParam(required = false) List<FitnessTrainingKind> kind,
			@RequestParam(required = false) Integer page, @RequestParam(required = false) Integer size,
			@RequestParam(required = false) List<String> sort) {
		return sessions.list(currentOwner.get(), new SessionFilter(from, to, kind), page, size, sort);
	}

	@PostMapping
	@Operation(operationId = "createFitnessTrainingSession", summary = "Log a training session")
	ResponseEntity<FitnessTrainingSessionView> create(@Valid @RequestBody FitnessTrainingSessionRequest request) {
		FitnessTrainingSessionView session = sessions.create(currentOwner.get(), request);
		return Locations.created(session.id(), session.version(), session);
	}

	@GetMapping("/{trainingSessionId}")
	@Operation(operationId = "getFitnessTrainingSession", summary = "A training session")
	ResponseEntity<FitnessTrainingSessionView> get(@PathVariable UUID trainingSessionId) {
		FitnessTrainingSessionView session = sessions.get(currentOwner.get(), trainingSessionId);
		return Locations.ok(session.version(), session);
	}

	@PutMapping("/{trainingSessionId}")
	@Operation(operationId = "replaceFitnessTrainingSession", summary = "Replace a training session")
	ResponseEntity<FitnessTrainingSessionView> replace(@PathVariable UUID trainingSessionId,
			@RequestHeader(name = ETags.IF_MATCH, required = false) String ifMatch,
			@Valid @RequestBody FitnessTrainingSessionRequest request) {
		FitnessTrainingSessionView session = sessions.replace(currentOwner.get(), trainingSessionId, ifMatch,
				request);
		return Locations.ok(session.version(), session);
	}

	@DeleteMapping("/{trainingSessionId}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@Operation(operationId = "deleteFitnessTrainingSession", summary = "Delete a training session")
	void delete(@PathVariable UUID trainingSessionId,
			@RequestHeader(name = ETags.IF_MATCH, required = false) String ifMatch) {
		sessions.delete(currentOwner.get(), trainingSessionId, ifMatch);
	}

}
