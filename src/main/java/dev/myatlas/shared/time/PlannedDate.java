package dev.myatlas.shared.time;

import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.constraints.NotNull;

/**
 * A business date with a precision, e.g. {@code { "date": "2027-07-01", "precision": "MONTH" }}. For
 * {@code MONTH}/{@code QUARTER}/{@code YEAR} the date is normalised to the first day of the period;
 * {@code DAY} and {@code APPROXIMATE} keep it. Never shifted by timezone.
 */
@Schema(description = "A date with a precision; MONTH, QUARTER and YEAR dates are normalised to the period start.")
public record PlannedDate(
		@Schema(requiredMode = RequiredMode.REQUIRED, example = "2027-07-01") @NotNull LocalDate date,
		@Schema(requiredMode = RequiredMode.REQUIRED) @NotNull DatePrecision precision) {

	public PlannedDate {
		if (date != null && precision != null) {
			date = normalise(date, precision);
		}
	}

	public static PlannedDate of(LocalDate date, DatePrecision precision) {
		return new PlannedDate(date, precision);
	}

	public static PlannedDate day(LocalDate date) {
		return new PlannedDate(date, DatePrecision.DAY);
	}

	/** {@code null} when the date is {@code null}; for mapping two nullable columns. */
	public static PlannedDate ofNullable(LocalDate date, DatePrecision precision) {
		return (date == null || precision == null) ? null : new PlannedDate(date, precision);
	}

	/** The first day the planned date can mean. */
	public LocalDate earliestDay() {
		return date;
	}

	/** The last day the planned date can mean ({@code APPROXIMATE} and {@code DAY}: the date itself). */
	public LocalDate latestDay() {
		return switch (precision) {
			case DAY, APPROXIMATE -> date;
			case MONTH -> date.with(TemporalAdjusters.lastDayOfMonth());
			case QUARTER -> date.plusMonths(2).with(TemporalAdjusters.lastDayOfMonth());
			case YEAR -> date.with(TemporalAdjusters.lastDayOfYear());
		};
	}

	static LocalDate normalise(LocalDate date, DatePrecision precision) {
		return switch (precision) {
			case DAY, APPROXIMATE -> date;
			case MONTH -> date.withDayOfMonth(1);
			case QUARTER -> LocalDate.of(date.getYear(), ((date.getMonthValue() - 1) / 3) * 3 + 1, 1);
			case YEAR -> LocalDate.of(date.getYear(), 1, 1);
		};
	}

}
