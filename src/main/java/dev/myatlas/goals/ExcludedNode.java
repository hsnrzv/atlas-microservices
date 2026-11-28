package dev.myatlas.goals;

import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;

/** A skipped or cancelled node left out of a progress calculation (FQ-5). */
public record ExcludedNode(@Schema(requiredMode = RequiredMode.REQUIRED) UUID nodeId,
		@Schema(requiredMode = RequiredMode.REQUIRED) String title) {
}
