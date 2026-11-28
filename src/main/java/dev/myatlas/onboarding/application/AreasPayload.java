package dev.myatlas.onboarding.application;

import java.util.List;

import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import dev.myatlas.ikigai.IkigaiAreaKey;

/** Payload of the step {@code areas} (FQ-17): the owner's focus Life Dimensions, replacing the previous selection. */
@Schema(name = "OnboardingAreas")
public record AreasPayload(@ArraySchema(maxItems = 7, schema = @Schema(requiredMode = RequiredMode.REQUIRED))
@Schema(requiredMode = RequiredMode.REQUIRED) @NotNull @Size(max = 7) List<@NotNull IkigaiAreaKey> areaKeys) {
}
