package dev.myatlas.career.api;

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

import dev.myatlas.career.application.SkillAssessmentRequest;
import dev.myatlas.career.application.SkillRequest;
import dev.myatlas.career.application.SkillService;
import dev.myatlas.career.application.SkillView;
import dev.myatlas.shared.CurrentOwner;
import dev.myatlas.shared.web.ETags;
import dev.myatlas.shared.web.PageResponse;
import dev.myatlas.shared.web.RetryOnConcurrentWrite;

@RestController
@RetryOnConcurrentWrite
@RequestMapping("/api/v1/career/skills")
@Tag(name = "Career")
class SkillController {

	private final SkillService skills;

	private final CurrentOwner currentOwner;

	SkillController(SkillService skills, CurrentOwner currentOwner) {
		this.skills = skills;
		this.currentOwner = currentOwner;
	}

	@GetMapping
	@Operation(operationId = "listSkills", summary = "The owner's skills (default sort: name)")
	PageResponse<SkillView> list(@RequestParam(required = false) UUID goalId,
			@RequestParam(required = false) Integer page, @RequestParam(required = false) Integer size,
			@RequestParam(required = false) List<String> sort) {
		return skills.list(currentOwner.get(), goalId, page, size, sort);
	}

	@PostMapping
	@Operation(operationId = "createSkill", summary = "Track a skill with an optional target level")
	ResponseEntity<SkillView> create(@Valid @RequestBody SkillRequest request) {
		SkillView skill = skills.create(currentOwner.get(), request);
		return Locations.created(skill.id(), skill.version(), skill);
	}

	@GetMapping("/{skillId}")
	@Operation(operationId = "getSkill", summary = "A skill with its current level and assessment history")
	ResponseEntity<SkillView> get(@PathVariable UUID skillId) {
		SkillView skill = skills.get(currentOwner.get(), skillId);
		return Locations.ok(skill.version(), skill);
	}

	@PutMapping("/{skillId}")
	@Operation(operationId = "replaceSkill", summary = "Replace a skill; its assessments stay")
	ResponseEntity<SkillView> replace(@PathVariable UUID skillId,
			@RequestHeader(name = ETags.IF_MATCH, required = false) String ifMatch,
			@Valid @RequestBody SkillRequest request) {
		SkillView skill = skills.replace(currentOwner.get(), skillId, ifMatch, request);
		return Locations.ok(skill.version(), skill);
	}

	@DeleteMapping("/{skillId}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@Operation(operationId = "deleteSkill",
			summary = "Delete a skill with its assessments; learning items lose the link")
	void delete(@PathVariable UUID skillId, @RequestHeader(name = ETags.IF_MATCH, required = false) String ifMatch) {
		skills.delete(currentOwner.get(), skillId, ifMatch);
	}

	@PostMapping("/{skillId}/assessments")
	@Operation(operationId = "assessSkill", summary = "Record a dated self-assessment (1-5)",
			description = "Returns the skill with its new current level and ETag.")
	ResponseEntity<SkillView> assess(@PathVariable UUID skillId,
			@Valid @RequestBody SkillAssessmentRequest request) {
		SkillView skill = skills.assess(currentOwner.get(), skillId, request);
		return Locations.ok(skill.version(), skill);
	}

	@DeleteMapping("/{skillId}/assessments/{assessmentId}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@Operation(operationId = "deleteSkillAssessment", summary = "Remove a self-assessment",
			description = "Requires the skill's If-Match.")
	void deleteAssessment(@PathVariable UUID skillId, @PathVariable UUID assessmentId,
			@RequestHeader(name = ETags.IF_MATCH, required = false) String ifMatch) {
		skills.deleteAssessment(currentOwner.get(), skillId, assessmentId, ifMatch);
	}

}
