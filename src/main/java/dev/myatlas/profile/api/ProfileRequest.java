package dev.myatlas.profile.api;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import dev.myatlas.profile.PersonalContext;
import dev.myatlas.profile.Preferences;

/** Body of {@code PUT /api/v1/profile}: the whole profile; {@code personalContext: null} clears it. */
record ProfileRequest(
		@Schema(requiredMode = RequiredMode.NOT_REQUIRED, nullable = true, maxLength = 100) @Size(max = 100) String displayName,
		@Schema(requiredMode = RequiredMode.REQUIRED) @NotNull @Valid Preferences preferences,
		@Schema(requiredMode = RequiredMode.NOT_REQUIRED, nullable = true) @Valid PersonalContext personalContext) {
}
