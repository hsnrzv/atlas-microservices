package dev.myatlas.hobbies.api;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.springframework.format.annotation.DateTimeFormat;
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
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import dev.myatlas.hobbies.application.HobbyPracticeSessionRequest;
import dev.myatlas.hobbies.application.HobbyPracticeSessionView;
import dev.myatlas.hobbies.application.PracticeSessionService;
import dev.myatlas.shared.CurrentOwner;
import dev.myatlas.shared.web.ETags;
import dev.myatlas.shared.web.PageResponse;
import dev.myatlas.shared.web.RetryOnConcurrentWrite;

@RestController
@RetryOnConcurrentWrite
@RequestMapping("/api/v1/hobbies/{hobbyId}/sessions")
@Tag(name = "Hobbies")
class PracticeSessionController {

	private final PracticeSessionService sessions;

	private final CurrentOwner currentOwner;

	PracticeSessionController(PracticeSessionService sessions, CurrentOwner currentOwner) {
		this.sessions = sessions;
		this.currentOwner = currentOwner;
	}

	@GetMapping
	@Operation(operationId = "listHobbyPracticeSessions",
			summary = "The practice sessions of a hobby (default sort: occurredOn, newest first)")
	PageResponse<HobbyPracticeSessionView> list(@PathVariable UUID hobbyId,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) @Parameter(
					description = "First day, inclusive") LocalDate from,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) @Parameter(
					description = "Last day, inclusive") LocalDate to,
			@RequestParam(required = false) Integer page, @RequestParam(required = false) Integer size,
			@RequestParam(required = false) List<String> sort) {
		return sessions.list(currentOwner.get(), hobbyId, from, to, page, size, sort);
	}

	@PostMapping
	@Operation(operationId = "createHobbyPracticeSession",
			summary = "Log a practice session (actual minutes on a day)",
			description = "Only an ACTIVE or PAUSED hobby takes new sessions (422).")
	ResponseEntity<HobbyPracticeSessionView> create(@PathVariable UUID hobbyId,
			@Valid @RequestBody HobbyPracticeSessionRequest request) {
		HobbyPracticeSessionView session = sessions.create(currentOwner.get(), hobbyId, request);
		return Locations.created(session.id(), session.version(), session);
	}

	@GetMapping("/{practiceSessionId}")
	@Operation(operationId = "getHobbyPracticeSession", summary = "A practice session")
	ResponseEntity<HobbyPracticeSessionView> get(@PathVariable UUID hobbyId, @PathVariable UUID practiceSessionId) {
		HobbyPracticeSessionView session = sessions.get(currentOwner.get(), hobbyId, practiceSessionId);
		return Locations.ok(session.version(), session);
	}

	@PutMapping("/{practiceSessionId}")
	@Operation(operationId = "replaceHobbyPracticeSession", summary = "Replace a practice session")
	ResponseEntity<HobbyPracticeSessionView> replace(@PathVariable UUID hobbyId,
			@PathVariable UUID practiceSessionId,
			@RequestHeader(name = ETags.IF_MATCH, required = false) String ifMatch,
			@Valid @RequestBody HobbyPracticeSessionRequest request) {
		HobbyPracticeSessionView session = sessions.replace(currentOwner.get(), hobbyId, practiceSessionId, ifMatch,
				request);
		return Locations.ok(session.version(), session);
	}

	@DeleteMapping("/{practiceSessionId}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@Operation(operationId = "deleteHobbyPracticeSession", summary = "Delete a practice session")
	void delete(@PathVariable UUID hobbyId, @PathVariable UUID practiceSessionId,
			@RequestHeader(name = ETags.IF_MATCH, required = false) String ifMatch) {
		sessions.delete(currentOwner.get(), hobbyId, practiceSessionId, ifMatch);
	}

}
