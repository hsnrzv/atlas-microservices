package dev.myatlas.ikigai;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;

/** One Life Dimension with the owner's settings (API-CONTRACT §9.4). */
public record IkigaiArea(@Schema(requiredMode = RequiredMode.REQUIRED) IkigaiAreaKey key,
		@Schema(requiredMode = RequiredMode.REQUIRED, example = "Career / Profession") String label,
		@Schema(requiredMode = RequiredMode.REQUIRED, example = "area-career") String colorToken,
		@Schema(requiredMode = RequiredMode.REQUIRED) int sortOrder,
		@Schema(requiredMode = RequiredMode.REQUIRED) boolean hidden,
		@Schema(requiredMode = RequiredMode.REQUIRED) boolean focused,
		@Schema(requiredMode = RequiredMode.REQUIRED) long version) {
}
