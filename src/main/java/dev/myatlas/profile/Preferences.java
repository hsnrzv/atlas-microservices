package dev.myatlas.profile;

import java.time.DayOfWeek;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.constraints.NotNull;

import dev.myatlas.shared.validation.IsoCurrency;
import dev.myatlas.shared.validation.LanguageTag;
import dev.myatlas.shared.validation.TimeZoneId;

/** Display and unit preferences of the owner (API-CONTRACT §9.2). */
public record Preferences(
		@Schema(requiredMode = RequiredMode.REQUIRED, example = "de-DE") @NotNull @LanguageTag String locale,
		@Schema(requiredMode = RequiredMode.REQUIRED, example = "Europe/Berlin") @NotNull @TimeZoneId String timezone,
		@Schema(requiredMode = RequiredMode.REQUIRED, example = "EUR") @NotNull @IsoCurrency String currency,
		@Schema(requiredMode = RequiredMode.REQUIRED) @NotNull DayOfWeek weekStart,
		@Schema(requiredMode = RequiredMode.REQUIRED) @NotNull MeasurementSystem measurementSystem,
		@Schema(requiredMode = RequiredMode.REQUIRED) @NotNull Theme theme) {

	/** The preferences of a newly registered owner. */
	public static final Preferences DEFAULTS = new Preferences("en", "UTC", "EUR", DayOfWeek.MONDAY,
			MeasurementSystem.METRIC, Theme.SYSTEM);

}
