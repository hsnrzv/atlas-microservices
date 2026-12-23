package dev.myatlas.fitness.api;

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

import dev.myatlas.fitness.application.FitnessProfileRequest;
import dev.myatlas.fitness.application.FitnessProfileService;
import dev.myatlas.fitness.application.FitnessProfileView;
import dev.myatlas.shared.CurrentOwner;
import dev.myatlas.shared.web.ETags;
import dev.myatlas.shared.web.RetryOnConcurrentWrite;

@RestController
@RetryOnConcurrentWrite
@RequestMapping("/api/v1/fitness/profile")
@Tag(name = "Fitness")
class FitnessProfileController {

	private final FitnessProfileService profiles;

	private final CurrentOwner currentOwner;

	FitnessProfileController(FitnessProfileService profiles, CurrentOwner currentOwner) {
		this.profiles = profiles;
		this.currentOwner = currentOwner;
	}

	@GetMapping
	@Operation(operationId = "getFitnessProfile", summary = "The owner's training cadence, rest days and fitness goal",
			description = "Empty with ETag \"0\" before the first write.")
	ResponseEntity<FitnessProfileView> get() {
		FitnessProfileView profile = profiles.get(currentOwner.get());
		return Locations.ok(profile.version(), profile);
	}

	@PutMapping
	@Operation(operationId = "replaceFitnessProfile", summary = "Replace the fitness profile",
			description = "Requires If-Match; \"0\" before the first write.")
	ResponseEntity<FitnessProfileView> replace(@RequestHeader(name = ETags.IF_MATCH, required = false) String ifMatch,
			@Valid @RequestBody FitnessProfileRequest request) {
		FitnessProfileView profile = profiles.replace(currentOwner.get(), ifMatch, request);
		return Locations.ok(profile.version(), profile);
	}

}
