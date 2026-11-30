package dev.myatlas.onboarding.api;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import dev.myatlas.onboarding.application.OnboardingService;
import dev.myatlas.onboarding.application.OnboardingView;
import dev.myatlas.shared.CurrentOwner;
import dev.myatlas.shared.web.RetryOnConcurrentWrite;

/** API-CONTRACT §9.3. Every call answers with the whole onboarding state; no {@code If-Match} (§3). */
@RestController
@RetryOnConcurrentWrite
@RequestMapping("/api/v1/onboarding")
@Tag(name = "Onboarding")
class OnboardingController {

	private final OnboardingService onboarding;

	private final CurrentOwner currentOwner;

	OnboardingController(OnboardingService onboarding, CurrentOwner currentOwner) {
		this.onboarding = onboarding;
		this.currentOwner = currentOwner;
	}

	@GetMapping
	@Operation(operationId = "getOnboarding", summary = "The owner's onboarding state")
	OnboardingView get() {
		return onboarding.get(currentOwner.get());
	}

	@PutMapping("/steps/{stepKey}")
	@Operation(operationId = "saveOnboardingStep", summary = "Save one wizard step and apply its payload")
	OnboardingView saveStep(
			@PathVariable @Schema(allowableValues = { "areas", "preferences", "personal-context",
					"financial-baseline" }) String stepKey,
			@Valid @RequestBody OnboardingStepRequest request) {
		return onboarding.saveStep(currentOwner.get(), stepKey, request.status(), request.payload());
	}

	@PostMapping("/complete")
	@Operation(operationId = "completeOnboarding", summary = "Mark the wizard complete (open steps count as skipped)")
	OnboardingView complete() {
		return onboarding.complete(currentOwner.get());
	}

	@PostMapping("/reopen")
	@Operation(operationId = "reopenOnboarding", summary = "Reopen the wizard from Settings")
	OnboardingView reopen() {
		return onboarding.reopen(currentOwner.get());
	}

}
