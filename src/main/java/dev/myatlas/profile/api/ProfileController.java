package dev.myatlas.profile.api;

import org.springframework.http.HttpHeaders;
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

import dev.myatlas.profile.application.ProfileService;
import dev.myatlas.profile.application.ProfileView;
import dev.myatlas.shared.CurrentOwner;
import dev.myatlas.shared.web.ETags;
import dev.myatlas.shared.web.RetryOnConcurrentWrite;

@RestController
@RetryOnConcurrentWrite
@RequestMapping("/api/v1/profile")
@Tag(name = "Profile")
class ProfileController {

	private final ProfileService profiles;

	private final CurrentOwner currentOwner;

	ProfileController(ProfileService profiles, CurrentOwner currentOwner) {
		this.profiles = profiles;
		this.currentOwner = currentOwner;
	}

	@GetMapping
	@Operation(operationId = "getProfile", summary = "The owner's profile, preferences and personal context")
	ResponseEntity<ProfileResponse> get() {
		return respond(profiles.get(currentOwner.get()));
	}

	@PutMapping
	@Operation(operationId = "replaceProfile", summary = "Replace the profile")
	ResponseEntity<ProfileResponse> replace(@RequestHeader(name = ETags.IF_MATCH, required = false) String ifMatch,
			@Valid @RequestBody ProfileRequest request) {
		return respond(profiles.replace(currentOwner.get(), ifMatch, request.displayName(), request.preferences(),
				request.personalContext()));
	}

	private static ResponseEntity<ProfileResponse> respond(ProfileView view) {
		return ResponseEntity.ok().header(HttpHeaders.ETAG, ETags.of(view.version())).body(ProfileResponse.of(view));
	}

}
