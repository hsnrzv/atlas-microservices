package dev.myatlas.fitness.api;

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

import dev.myatlas.fitness.application.FitnessProductNoteRequest;
import dev.myatlas.fitness.application.FitnessProductNoteService;
import dev.myatlas.fitness.application.FitnessProductNoteView;
import dev.myatlas.fitness.domain.FitnessProductStatus;
import dev.myatlas.shared.CurrentOwner;
import dev.myatlas.shared.web.ETags;
import dev.myatlas.shared.web.PageResponse;
import dev.myatlas.shared.web.RetryOnConcurrentWrite;

@RestController
@RetryOnConcurrentWrite
@RequestMapping("/api/v1/fitness/products")
@Tag(name = "Fitness")
class FitnessProductNoteController {

	private final FitnessProductNoteService products;

	private final CurrentOwner currentOwner;

	FitnessProductNoteController(FitnessProductNoteService products, CurrentOwner currentOwner) {
		this.products = products;
		this.currentOwner = currentOwner;
	}

	@GetMapping
	@Operation(operationId = "listFitnessProductNotes", summary = "The owner's product notes (default sort: name)")
	PageResponse<FitnessProductNoteView> list(@RequestParam(required = false) List<FitnessProductStatus> status,
			@RequestParam(required = false) Integer page, @RequestParam(required = false) Integer size,
			@RequestParam(required = false) List<String> sort) {
		return products.list(currentOwner.get(), status, page, size, sort);
	}

	@PostMapping
	@Operation(operationId = "createFitnessProductNote",
			summary = "Note a supplement, equipment or nutrition product (cost is information only)")
	ResponseEntity<FitnessProductNoteView> create(@Valid @RequestBody FitnessProductNoteRequest request) {
		FitnessProductNoteView product = products.create(currentOwner.get(), request);
		return Locations.created(product.id(), product.version(), product);
	}

	@GetMapping("/{productNoteId}")
	@Operation(operationId = "getFitnessProductNote", summary = "A product note")
	ResponseEntity<FitnessProductNoteView> get(@PathVariable UUID productNoteId) {
		FitnessProductNoteView product = products.get(currentOwner.get(), productNoteId);
		return Locations.ok(product.version(), product);
	}

	@PutMapping("/{productNoteId}")
	@Operation(operationId = "replaceFitnessProductNote", summary = "Replace a product note")
	ResponseEntity<FitnessProductNoteView> replace(@PathVariable UUID productNoteId,
			@RequestHeader(name = ETags.IF_MATCH, required = false) String ifMatch,
			@Valid @RequestBody FitnessProductNoteRequest request) {
		FitnessProductNoteView product = products.replace(currentOwner.get(), productNoteId, ifMatch,
				request);
		return Locations.ok(product.version(), product);
	}

	@DeleteMapping("/{productNoteId}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@Operation(operationId = "deleteFitnessProductNote", summary = "Delete a product note")
	void delete(@PathVariable UUID productNoteId,
			@RequestHeader(name = ETags.IF_MATCH, required = false) String ifMatch) {
		products.delete(currentOwner.get(), productNoteId, ifMatch);
	}

}
