package dev.myatlas.capacity.api;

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

import dev.myatlas.capacity.application.CommitmentCreateRequest;
import dev.myatlas.capacity.application.CommitmentPatch;
import dev.myatlas.capacity.application.CommitmentService;
import dev.myatlas.capacity.application.CommitmentView;
import dev.myatlas.shared.CurrentOwner;
import dev.myatlas.shared.web.ETags;
import dev.myatlas.shared.web.PageResponse;
import dev.myatlas.shared.web.RetryOnConcurrentWrite;

/** Fixed time commitments (API-CONTRACT §9.9, BE-6.11). */
@RestController
@RetryOnConcurrentWrite
@RequestMapping("/api/v1/capacity/commitments")
@Tag(name = "Capacity commitments")
class CommitmentController {

	private final CommitmentService commitments;

	private final CurrentOwner currentOwner;

	CommitmentController(CommitmentService commitments, CurrentOwner currentOwner) {
		this.commitments = commitments;
		this.currentOwner = currentOwner;
	}

	@GetMapping
	@Operation(operationId = "listCapacityCommitments",
			summary = "The owner's time commitments; sort by title, effectiveFrom (default) or createdAt")
	PageResponse<CommitmentView> list(@RequestParam(required = false) Integer page,
			@RequestParam(required = false) Integer size, @RequestParam(required = false) List<String> sort) {
		return commitments.list(currentOwner.get(), page, size, sort);
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	@Operation(operationId = "createCapacityCommitment", summary = "Add a weekly or one-time time commitment")
	ResponseEntity<CommitmentView> create(@Valid @RequestBody CommitmentCreateRequest request) {
		CommitmentView commitment = commitments.create(currentOwner.get(), request);
		return Locations.created(commitment.id(), commitment.version(), commitment);
	}

	@GetMapping("/{commitmentId}")
	@Operation(operationId = "getCapacityCommitment", summary = "A time commitment")
	ResponseEntity<CommitmentView> get(@PathVariable UUID commitmentId) {
		CommitmentView commitment = commitments.get(currentOwner.get(), commitmentId);
		return Locations.ok(commitment.version(), commitment);
	}

	@PatchMapping(path = "/{commitmentId}", consumes = { "application/merge-patch+json", "application/json" })
	@Operation(operationId = "patchCapacityCommitment", summary = "Edit a time commitment (merge patch)")
	ResponseEntity<CommitmentView> patch(@PathVariable UUID commitmentId,
			@RequestHeader(name = ETags.IF_MATCH, required = false) String ifMatch,
			@Valid @RequestBody CommitmentPatch patch) {
		CommitmentView commitment = commitments.patch(currentOwner.get(), commitmentId, ifMatch, patch);
		return Locations.ok(commitment.version(), commitment);
	}

	@DeleteMapping("/{commitmentId}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@Operation(operationId = "deleteCapacityCommitment", summary = "Delete a time commitment")
	void delete(@PathVariable UUID commitmentId,
			@RequestHeader(name = ETags.IF_MATCH, required = false) String ifMatch) {
		commitments.delete(currentOwner.get(), commitmentId, ifMatch);
	}

}
