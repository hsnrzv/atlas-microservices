package dev.myatlas.freelance.api;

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

import dev.myatlas.freelance.application.FreelanceProfileRequest;
import dev.myatlas.freelance.application.FreelanceProfileService;
import dev.myatlas.freelance.application.FreelanceProfileView;
import dev.myatlas.shared.CurrentOwner;
import dev.myatlas.shared.web.ETags;
import dev.myatlas.shared.web.RetryOnConcurrentWrite;

@RestController
@RetryOnConcurrentWrite
@RequestMapping("/api/v1/freelance/profile")
@Tag(name = "Freelance")
class FreelanceProfileController {

	private final FreelanceProfileService profiles;

	private final CurrentOwner currentOwner;

	FreelanceProfileController(FreelanceProfileService profiles, CurrentOwner currentOwner) {
		this.profiles = profiles;
		this.currentOwner = currentOwner;
	}

	@GetMapping
	@Operation(operationId = "getFreelanceProfile",
			summary = "The owner's side-business target income and desired projects",
			description = "Empty with ETag \"0\" before the first write.")
	ResponseEntity<FreelanceProfileView> get() {
		FreelanceProfileView profile = profiles.get(currentOwner.get());
		return Locations.ok(profile.version(), profile);
	}

	@PutMapping
	@Operation(operationId = "replaceFreelanceProfile", summary = "Replace the freelance profile",
			description = "Requires If-Match; \"0\" before the first write.")
	ResponseEntity<FreelanceProfileView> replace(
			@RequestHeader(name = ETags.IF_MATCH, required = false) String ifMatch,
			@Valid @RequestBody FreelanceProfileRequest request) {
		FreelanceProfileView profile = profiles.replace(currentOwner.get(), ifMatch, request);
		return Locations.ok(profile.version(), profile);
	}

}
