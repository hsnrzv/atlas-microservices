package dev.myatlas.capacity.api;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import dev.myatlas.capacity.application.AvailabilityRequest;
import dev.myatlas.capacity.application.AvailabilityService;
import dev.myatlas.capacity.application.AvailabilityView;
import dev.myatlas.shared.CurrentOwner;
import dev.myatlas.shared.web.ETags;
import dev.myatlas.shared.web.RetryOnConcurrentWrite;

/** Weekly availability (API-CONTRACT §9.9, BE-6.10). */
@RestController
@RetryOnConcurrentWrite
@RequestMapping("/api/v1/capacity/availability")
@Tag(name = "Capacity availability")
class AvailabilityController {

	private final AvailabilityService availability;

	private final CurrentOwner currentOwner;

	AvailabilityController(AvailabilityService availability, CurrentOwner currentOwner) {
		this.availability = availability;
		this.currentOwner = currentOwner;
	}

	@GetMapping
	@Operation(operationId = "getCapacityAvailability",
			summary = "The owner's weekly availability entries (version 0 and empty before the first write)")
	ResponseEntity<AvailabilityView> get() {
		AvailabilityView view = availability.get(currentOwner.get());
		return Locations.ok(view.version(), view);
	}

	@PutMapping
	@Operation(operationId = "replaceCapacityAvailability",
			summary = "Replace all availability entries (If-Match: \"0\" before the first write)")
	ResponseEntity<AvailabilityView> replace(@RequestHeader(name = ETags.IF_MATCH, required = false) String ifMatch,
			@Valid @RequestBody AvailabilityRequest request) {
		AvailabilityView view = availability.replace(currentOwner.get(), ifMatch, request);
		return Locations.ok(view.version(), view);
	}

}
