package dev.myatlas.career.application;

import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;

/** {@code PUT /career/profile} (full replacement; blank texts are stored as {@code null}). */
@Schema(name = "CareerProfileRequest")
public record CareerProfileRequest(
		@Schema(nullable = true, maxLength = 200, example = "Backend developer") @Size(max = 200) String currentRole,
		@Schema(nullable = true, maxLength = 200, example = "Solution architect") @Size(max = 200) String targetRole,
		@Schema(nullable = true, description = "The goal that plans the transition") UUID goalId,
		@Schema(nullable = true, maxLength = 2000) @Size(max = 2000) String notes) {
}
