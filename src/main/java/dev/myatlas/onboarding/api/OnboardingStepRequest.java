package dev.myatlas.onboarding.api;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.constraints.NotNull;
import tools.jackson.databind.JsonNode;

import dev.myatlas.onboarding.application.AreasPayload;
import dev.myatlas.onboarding.application.StepOutcome;
import dev.myatlas.profile.PersonalContext;
import dev.myatlas.profile.Preferences;

/**
 * Body of {@code PUT /onboarding/steps/{stepKey}}. The payload's shape depends on the step: {@code areas} takes
 * {@code OnboardingAreas}, {@code preferences} takes {@code Preferences}, {@code personal-context} takes
 * {@code PersonalContext}. {@code null} with {@code COMPLETED} confirms the current data.
 */
record OnboardingStepRequest(@Schema(requiredMode = RequiredMode.REQUIRED) @NotNull StepOutcome status,
		@Schema(requiredMode = RequiredMode.NOT_REQUIRED, nullable = true,
				oneOf = { AreasPayload.class, Preferences.class, PersonalContext.class }) JsonNode payload) {
}
