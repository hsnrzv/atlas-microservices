package dev.myatlas.finance.api;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import dev.myatlas.finance.application.ProjectionSnapshotRequest;
import dev.myatlas.finance.application.ProjectionSnapshotView;
import dev.myatlas.finance.application.SnapshotService;
import dev.myatlas.shared.CurrentOwner;
import dev.myatlas.shared.web.PageResponse;

@RestController
@RequestMapping("/api/v1/finance/projection-snapshots")
@Tag(name = "Finance")
class SnapshotController {

	private final SnapshotService snapshots;

	private final CurrentOwner currentOwner;

	SnapshotController(SnapshotService snapshots, CurrentOwner currentOwner) {
		this.snapshots = snapshots;
		this.currentOwner = currentOwner;
	}

	@PostMapping
	@Operation(operationId = "createProjectionSnapshot",
			summary = "Calculate a projection and store it with its inputs and calculation version",
			description = "The latest 12 snapshots per scenario (or without one) are kept; older ones are removed.")
	ResponseEntity<ProjectionSnapshotView> create(@Valid @RequestBody ProjectionSnapshotRequest request) {
		ProjectionSnapshotView snapshot = snapshots.create(currentOwner.get(), request);
		return ResponseEntity
			.created(ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(snapshot.id())
				.toUri())
			.body(snapshot);
	}

	@GetMapping
	@Operation(operationId = "listProjectionSnapshots", summary = "Stored projections, newest first (without results)")
	PageResponse<ProjectionSnapshotView> list(@RequestParam(required = false) UUID scenarioId,
			@RequestParam(required = false) Integer page, @RequestParam(required = false) Integer size) {
		return snapshots.list(currentOwner.get(), scenarioId, page, size);
	}

	@GetMapping("/{snapshotId}")
	@Operation(operationId = "getProjectionSnapshot", summary = "A stored projection with its inputs")
	ProjectionSnapshotView get(@PathVariable UUID snapshotId) {
		return snapshots.get(currentOwner.get(), snapshotId);
	}

	@DeleteMapping("/{snapshotId}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@Operation(operationId = "deleteProjectionSnapshot", summary = "Delete a stored projection")
	void delete(@PathVariable UUID snapshotId) {
		snapshots.delete(currentOwner.get(), snapshotId);
	}

}
