package dev.myatlas.goals.api;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import dev.myatlas.goals.application.GoalLinkRequest;
import dev.myatlas.goals.application.GoalLinkView;
import dev.myatlas.goals.application.LinkService;
import dev.myatlas.shared.CurrentOwner;
import dev.myatlas.shared.web.ETags;
import dev.myatlas.shared.web.RetryOnConcurrentWrite;

/** Typed links between goals (API-CONTRACT §9.5). */
@RestController
@RetryOnConcurrentWrite
@RequestMapping("/api/v1/goals/{goalId}/links")
@Tag(name = "Goal links")
class LinkController {

	private final LinkService links;

	private final CurrentOwner currentOwner;

	LinkController(LinkService links, CurrentOwner currentOwner) {
		this.links = links;
		this.currentOwner = currentOwner;
	}

	@GetMapping
	@Operation(operationId = "listGoalLinks", summary = "Links from and to the goal (unpaginated)")
	List<GoalLinkView> list(@PathVariable UUID goalId) {
		return links.list(currentOwner.get(), goalId);
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	@Operation(operationId = "createGoalLink",
			summary = "Link the goal to another goal (200 if the link exists already; DEPENDS_ON without cycles)")
	ResponseEntity<GoalLinkView> create(@PathVariable UUID goalId, @Valid @RequestBody GoalLinkRequest request) {
		LinkService.LinkResult result = links.create(currentOwner.get(), goalId, request);
		GoalLinkView link = result.link();
		return Locations.createdOrExisting(result.created(), link.id(), link.version(), link);
	}

	@DeleteMapping("/{linkId}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@Operation(operationId = "deleteGoalLink", summary = "Remove a link")
	void delete(@PathVariable UUID goalId, @PathVariable UUID linkId,
			@RequestHeader(name = ETags.IF_MATCH, required = false) String ifMatch) {
		links.delete(currentOwner.get(), goalId, linkId, ifMatch);
	}

}
