package dev.myatlas.profile.api;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import dev.myatlas.shared.CurrentOwner;
import dev.myatlas.shared.security.CurrentSubject;

/**
 * Who is signed in (bff-session.md §3.2): the SPA's first call, which also creates the owner just in time. Works for
 * browser sessions and bearer tokens alike.
 */
@RestController
@Tag(name = "Profile")
class MeController {

	private final CurrentOwner currentOwner;

	private final CurrentSubject currentSubject;

	MeController(CurrentOwner currentOwner, CurrentSubject currentSubject) {
		this.currentOwner = currentOwner;
		this.currentSubject = currentSubject;
	}

	@GetMapping("/api/v1/me")
	@Operation(operationId = "getMe", summary = "The signed-in user: display name from the identity provider")
	MeResponse get() {
		currentOwner.get();
		return new MeResponse(currentSubject.displayName());
	}

}
