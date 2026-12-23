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

import dev.myatlas.career.application.LearningItemRequest;
import dev.myatlas.career.application.LearningItemService;
import dev.myatlas.career.application.LearningItemService.ItemFilter;
import dev.myatlas.career.application.LearningItemView;
import dev.myatlas.career.domain.LearningItemKind;
import dev.myatlas.career.domain.LearningItemStatus;
import dev.myatlas.shared.CurrentOwner;
import dev.myatlas.shared.web.ETags;
import dev.myatlas.shared.web.PageResponse;
import dev.myatlas.shared.web.RetryOnConcurrentWrite;

@RestController
@RetryOnConcurrentWrite
@RequestMapping("/api/v1/career/learning-items")
@Tag(name = "Career")
class LearningItemController {

	private final LearningItemService items;

	private final CurrentOwner currentOwner;

	LearningItemController(LearningItemService items, CurrentOwner currentOwner) {
		this.items = items;
		this.currentOwner = currentOwner;
	}

	@GetMapping
	@Operation(operationId = "listLearningItems", summary = "The owner's learning items (default sort: createdAt)")
	PageResponse<LearningItemView> list(@RequestParam(required = false) UUID goalId,
			@RequestParam(required = false) List<LearningItemKind> kind,
			@RequestParam(required = false) List<LearningItemStatus> status,
			@RequestParam(required = false) UUID skillId, @RequestParam(required = false) Integer page,
			@RequestParam(required = false) Integer size, @RequestParam(required = false) List<String> sort) {
		return items.list(currentOwner.get(), new ItemFilter(goalId, kind, status, skillId), page, size, sort);
	}

	@PostMapping
	@Operation(operationId = "createLearningItem",
			summary = "Add a book, course, certification, practice project or other learning item")
	ResponseEntity<LearningItemView> create(@Valid @RequestBody LearningItemRequest request) {
		LearningItemView item = items.create(currentOwner.get(), request);
		return Locations.created(item.id(), item.version(), item);
	}

	@GetMapping("/{itemId}")
	@Operation(operationId = "getLearningItem", summary = "A learning item")
	ResponseEntity<LearningItemView> get(@PathVariable UUID itemId) {
		LearningItemView item = items.get(currentOwner.get(), itemId);
		return Locations.ok(item.version(), item);
	}

	@PutMapping("/{itemId}")
	@Operation(operationId = "replaceLearningItem", summary = "Replace a learning item")
	ResponseEntity<LearningItemView> replace(@PathVariable UUID itemId,
			@RequestHeader(name = ETags.IF_MATCH, required = false) String ifMatch,
			@Valid @RequestBody LearningItemRequest request) {
		LearningItemView item = items.replace(currentOwner.get(), itemId, ifMatch, request);
		return Locations.ok(item.version(), item);
	}

	@DeleteMapping("/{itemId}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@Operation(operationId = "deleteLearningItem", summary = "Delete a learning item")
	void delete(@PathVariable UUID itemId, @RequestHeader(name = ETags.IF_MATCH, required = false) String ifMatch) {
		items.delete(currentOwner.get(), itemId, ifMatch);
	}

}
