package dev.myatlas.export.application;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;

import dev.myatlas.ikigai.IkigaiAreaKey;
import dev.myatlas.profile.Theme;

/**
 * What a renderer needs besides the items: when the export was generated, the owner's display preferences (dates are
 * formatted in the owner's locale and timezone, §14.2) and the Life Dimensions the export uses.
 */
@Schema(name = "ExportContext")
public record ExportContextView(@Schema(requiredMode = RequiredMode.REQUIRED) Instant generatedAt,
		@Schema(requiredMode = RequiredMode.REQUIRED, description = "Today in the owner's timezone") LocalDate today,
		@Schema(requiredMode = RequiredMode.REQUIRED, example = "de-DE") String locale,
		@Schema(requiredMode = RequiredMode.REQUIRED, example = "Europe/Berlin") String timezone,
		@Schema(requiredMode = RequiredMode.REQUIRED) DayOfWeek weekStart,
		@Schema(requiredMode = RequiredMode.REQUIRED, description = "The owner's theme, the default export theme") Theme theme,
		@Schema(requiredMode = RequiredMode.REQUIRED,
				description = "The Life Dimensions of the exported goals in the owner's display order, for the legend") List<Area> areas) {

	/** A Life Dimension with the owner's label and colour token. */
	@Schema(name = "ExportArea")
	public record Area(@Schema(requiredMode = RequiredMode.REQUIRED) IkigaiAreaKey key,
			@Schema(requiredMode = RequiredMode.REQUIRED, example = "Career / Profession") String label,
			@Schema(requiredMode = RequiredMode.REQUIRED, example = "area-career") String colorToken) {
	}

}
