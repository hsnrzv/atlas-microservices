package dev.myatlas.onboarding.application;

import java.time.Instant;
import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;

import dev.myatlas.onboarding.domain.OnboardingStatus;
import dev.myatlas.onboarding.domain.StepStatus;

/** {@code GET /api/v1/onboarding}: overall status and every step in wizard order (API-CONTRACT §9.3). */
@Schema(name = "Onboarding")
public record OnboardingView(@Schema(requiredMode = RequiredMode.REQUIRED) OnboardingStatus status,
		@Schema(requiredMode = RequiredMode.REQUIRED) List<Step> steps,
		@Schema(requiredMode = RequiredMode.REQUIRED, nullable = true) Instant completedAt) {

	@Schema(name = "OnboardingStep")
	public record Step(@Schema(requiredMode = RequiredMode.REQUIRED,
			allowableValues = { "areas", "preferences", "personal-context", "financial-baseline" }) String key,
			@Schema(requiredMode = RequiredMode.REQUIRED) StepStatus status) {
	}

}
