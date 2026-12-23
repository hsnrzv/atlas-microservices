package dev.myatlas.freelance.api;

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

import dev.myatlas.freelance.application.FreelanceProjectRequest;
import dev.myatlas.freelance.application.FreelanceProjectService;
import dev.myatlas.freelance.application.FreelanceProjectService.ProjectFilter;
import dev.myatlas.freelance.application.FreelanceProjectView;
import dev.myatlas.freelance.domain.FreelanceProjectStage;
import dev.myatlas.shared.CurrentOwner;
import dev.myatlas.shared.web.ETags;
import dev.myatlas.shared.web.PageResponse;
import dev.myatlas.shared.web.RetryOnConcurrentWrite;

@RestController
@RetryOnConcurrentWrite
@RequestMapping("/api/v1/freelance/projects")
@Tag(name = "Freelance")
class FreelanceProjectController {

	private final FreelanceProjectService projects;

	private final CurrentOwner currentOwner;

	FreelanceProjectController(FreelanceProjectService projects, CurrentOwner currentOwner) {
		this.projects = projects;
		this.currentOwner = currentOwner;
	}

	@GetMapping
	@Operation(operationId = "listFreelanceProjects",
			summary = "The owner's side-business projects (default sort: stage in pipeline order, then name)")
	PageResponse<FreelanceProjectView> list(@RequestParam(required = false) List<FreelanceProjectStage> stage,
			@RequestParam(required = false) UUID goalId, @RequestParam(required = false) Integer page,
			@RequestParam(required = false) Integer size, @RequestParam(required = false) List<String> sort) {
		return projects.list(currentOwner.get(), new ProjectFilter(stage, goalId), page, size, sort);
	}

	@PostMapping
	@Operation(operationId = "createFreelanceProject", summary = "Add a project to the side-business pipeline")
	ResponseEntity<FreelanceProjectView> create(@Valid @RequestBody FreelanceProjectRequest request) {
		FreelanceProjectView project = projects.create(currentOwner.get(), request);
		return Locations.created(project.id(), project.version(), project);
	}

	@GetMapping("/{freelanceProjectId}")
	@Operation(operationId = "getFreelanceProject", summary = "A side-business project")
	ResponseEntity<FreelanceProjectView> get(@PathVariable UUID freelanceProjectId) {
		FreelanceProjectView project = projects.get(currentOwner.get(), freelanceProjectId);
		return Locations.ok(project.version(), project);
	}

	@PutMapping("/{freelanceProjectId}")
	@Operation(operationId = "replaceFreelanceProject", summary = "Replace a project")
	ResponseEntity<FreelanceProjectView> replace(@PathVariable UUID freelanceProjectId,
			@RequestHeader(name = ETags.IF_MATCH, required = false) String ifMatch,
			@Valid @RequestBody FreelanceProjectRequest request) {
		FreelanceProjectView project = projects.replace(currentOwner.get(), freelanceProjectId, ifMatch, request);
		return Locations.ok(project.version(), project);
	}

	@DeleteMapping("/{freelanceProjectId}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@Operation(operationId = "deleteFreelanceProject", summary = "Delete a project with its time entries")
	void delete(@PathVariable UUID freelanceProjectId,
			@RequestHeader(name = ETags.IF_MATCH, required = false) String ifMatch) {
		projects.delete(currentOwner.get(), freelanceProjectId, ifMatch);
	}

}
