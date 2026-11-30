package dev.myatlas.goals.api;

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

import dev.myatlas.goals.application.NoteCreateRequest;
import dev.myatlas.goals.application.NotePatch;
import dev.myatlas.goals.application.NoteService;
import dev.myatlas.goals.application.NoteView;
import dev.myatlas.shared.CurrentOwner;
import dev.myatlas.shared.web.ETags;
import dev.myatlas.shared.web.PageResponse;
import dev.myatlas.shared.web.RetryOnConcurrentWrite;

/** Notes on goals and nodes (API-CONTRACT §9.6, FQ-9, FQ-21). */
@RestController
@RetryOnConcurrentWrite
@RequestMapping("/api/v1/goals/{goalId}/notes")
@Tag(name = "Goal notes")
class NoteController {

	private final NoteService notes;

	private final CurrentOwner currentOwner;

	NoteController(NoteService notes, CurrentOwner currentOwner) {
		this.notes = notes;
		this.currentOwner = currentOwner;
	}

	@GetMapping
	@Operation(operationId = "listGoalNotes", summary = "The goal's notes, newest first; nodeId filters to one node")
	PageResponse<NoteView> list(@PathVariable UUID goalId, @RequestParam(required = false) UUID nodeId,
			@RequestParam(required = false) Integer page, @RequestParam(required = false) Integer size,
			@RequestParam(required = false) List<String> sort) {
		return notes.list(currentOwner.get(), goalId, nodeId, page, size, sort);
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	@Operation(operationId = "createGoalNote", summary = "Add a note to the goal or one of its nodes")
	ResponseEntity<NoteView> create(@PathVariable UUID goalId, @Valid @RequestBody NoteCreateRequest request) {
		NoteView note = notes.create(currentOwner.get(), goalId, request);
		return Locations.created(note.id(), note.version(), note);
	}

	@GetMapping("/{noteId}")
	@Operation(operationId = "getGoalNote", summary = "A note")
	ResponseEntity<NoteView> get(@PathVariable UUID goalId, @PathVariable UUID noteId) {
		NoteView note = notes.get(currentOwner.get(), goalId, noteId);
		return Locations.ok(note.version(), note);
	}

	@PatchMapping(path = "/{noteId}", consumes = { "application/merge-patch+json", "application/json" })
	@Operation(operationId = "patchGoalNote", summary = "Edit a note (merge patch)")
	ResponseEntity<NoteView> patch(@PathVariable UUID goalId, @PathVariable UUID noteId,
			@RequestHeader(name = ETags.IF_MATCH, required = false) String ifMatch,
			@Valid @RequestBody NotePatch patch) {
		NoteView note = notes.patch(currentOwner.get(), goalId, noteId, ifMatch, patch);
		return Locations.ok(note.version(), note);
	}

	@DeleteMapping("/{noteId}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@Operation(operationId = "deleteGoalNote", summary = "Delete a note")
	void delete(@PathVariable UUID goalId, @PathVariable UUID noteId,
			@RequestHeader(name = ETags.IF_MATCH, required = false) String ifMatch) {
		notes.delete(currentOwner.get(), goalId, noteId, ifMatch);
	}

}
