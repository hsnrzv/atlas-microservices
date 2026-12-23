package dev.myatlas.freelance.api;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.format.annotation.DateTimeFormat.ISO;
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

import dev.myatlas.freelance.application.FreelanceTimeEntryRequest;
import dev.myatlas.freelance.application.FreelanceTimeEntryService;
import dev.myatlas.freelance.application.FreelanceTimeEntryView;
import dev.myatlas.shared.CurrentOwner;
import dev.myatlas.shared.web.ETags;
import dev.myatlas.shared.web.PageResponse;
import dev.myatlas.shared.web.RetryOnConcurrentWrite;

@RestController
@RetryOnConcurrentWrite
@RequestMapping("/api/v1/freelance/projects/{freelanceProjectId}/time-entries")
@Tag(name = "Freelance")
class FreelanceTimeEntryController {

	private final FreelanceTimeEntryService entries;

	private final CurrentOwner currentOwner;

	FreelanceTimeEntryController(FreelanceTimeEntryService entries, CurrentOwner currentOwner) {
		this.entries = entries;
		this.currentOwner = currentOwner;
	}

	@GetMapping
	@Operation(operationId = "listFreelanceTimeEntries",
			summary = "Time logged on a project (default sort: occurredOn descending)")
	PageResponse<FreelanceTimeEntryView> list(@PathVariable UUID freelanceProjectId,
			@RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate from,
			@RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate to,
			@RequestParam(required = false) Integer page, @RequestParam(required = false) Integer size,
			@RequestParam(required = false) List<String> sort) {
		return entries.list(currentOwner.get(), freelanceProjectId, from, to, page, size, sort);
	}

	@PostMapping
	@Operation(operationId = "createFreelanceTimeEntry", summary = "Log time on a project that is not lost")
	ResponseEntity<FreelanceTimeEntryView> create(@PathVariable UUID freelanceProjectId,
			@Valid @RequestBody FreelanceTimeEntryRequest request) {
		FreelanceTimeEntryView entry = entries.create(currentOwner.get(), freelanceProjectId, request);
		return Locations.created(entry.id(), entry.version(), entry);
	}

	@GetMapping("/{timeEntryId}")
	@Operation(operationId = "getFreelanceTimeEntry", summary = "A time entry")
	ResponseEntity<FreelanceTimeEntryView> get(@PathVariable UUID freelanceProjectId,
			@PathVariable UUID timeEntryId) {
		FreelanceTimeEntryView entry = entries.get(currentOwner.get(), freelanceProjectId, timeEntryId);
		return Locations.ok(entry.version(), entry);
	}

	@PutMapping("/{timeEntryId}")
	@Operation(operationId = "replaceFreelanceTimeEntry", summary = "Replace a time entry")
	ResponseEntity<FreelanceTimeEntryView> replace(@PathVariable UUID freelanceProjectId,
			@PathVariable UUID timeEntryId, @RequestHeader(name = ETags.IF_MATCH, required = false) String ifMatch,
			@Valid @RequestBody FreelanceTimeEntryRequest request) {
		FreelanceTimeEntryView entry = entries.replace(currentOwner.get(), freelanceProjectId, timeEntryId, ifMatch,
				request);
		return Locations.ok(entry.version(), entry);
	}

	@DeleteMapping("/{timeEntryId}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@Operation(operationId = "deleteFreelanceTimeEntry", summary = "Delete a time entry")
	void delete(@PathVariable UUID freelanceProjectId, @PathVariable UUID timeEntryId,
			@RequestHeader(name = ETags.IF_MATCH, required = false) String ifMatch) {
		entries.delete(currentOwner.get(), freelanceProjectId, timeEntryId, ifMatch);
	}

}
