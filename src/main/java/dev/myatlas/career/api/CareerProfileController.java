package dev.myatlas.career.api;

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

import dev.myatlas.career.application.CareerProfileRequest;
import dev.myatlas.career.application.CareerProfileService;
import dev.myatlas.career.application.CareerProfileView;
import dev.myatlas.shared.CurrentOwner;
import dev.myatlas.shared.web.ETags;
import dev.myatlas.shared.web.RetryOnConcurrentWrite;

@RestController
@RetryOnConcurrentWrite
@RequestMapping("/api/v1/career/profile")
@Tag(name = "Career")
class CareerProfileController {

	private final CareerProfileService profiles;

	private final CurrentOwner currentOwner;

	CareerProfileController(CareerProfileService profiles, CurrentOwner currentOwner) {
		this.profiles = profiles;
		this.currentOwner = currentOwner;
	}

	@GetMapping
	@Operation(operationId = "getCareerProfile", summary = "The owner's current and target role",
			description = "Empty with ETag \"0\" before the first write.")
	ResponseEntity<CareerProfileView> get() {
		CareerProfileView profile = profiles.get(currentOwner.get());
		return Locations.ok(profile.version(), profile);
	}

	@PutMapping
	@Operation(operationId = "replaceCareerProfile", summary = "Replace the career profile",
			description = "Requires If-Match; \"0\" before the first write.")
	ResponseEntity<CareerProfileView> replace(@RequestHeader(name = ETags.IF_MATCH, required = false) String ifMatch,
			@Valid @RequestBody CareerProfileRequest request) {
		CareerProfileView profile = profiles.replace(currentOwner.get(), ifMatch, request);
		return Locations.ok(profile.version(), profile);
	}

}
