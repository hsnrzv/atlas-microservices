package dev.myatlas.hobbies.application;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;

import dev.myatlas.shared.error.FieldViolation;

/**
 * "Not in the future" for dates the owner entered. The module has no access to the owner's timezone, so a date is in
 * the future only when it is after today everywhere on earth (UTC+14); the owner's local today is never rejected.
 */
final class Today {

	private static final ZoneOffset EARLIEST_ZONE = ZoneOffset.ofHours(14);

	private Today() {
	}

	static LocalDate latest(Clock clock) {
		return LocalDate.now(clock.withZone(EARLIEST_ZONE));
	}

	/** A {@code PastOrPresent} violation of {@code field}, or {@code null} if the date is not in the future. */
	static FieldViolation notInFuture(String field, LocalDate date, Clock clock) {
		return date != null && date.isAfter(latest(clock))
				? FieldViolation.of(field, "PastOrPresent", "must not be in the future") : null;
	}

}
