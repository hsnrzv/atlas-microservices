package dev.myatlas.fitness.application;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;

import dev.myatlas.shared.error.AtlasException;

/** Shared input rules of the fitness module; messages never echo the entered values (sensitive data). */
final class Inputs {

	/** The earliest time zone in use (UTC+14): a date that is today anywhere on Earth is never "in the future". */
	private static final ZoneOffset EARLIEST_ZONE = ZoneOffset.ofHours(14);

	private Inputs() {
	}

	/** {@code 400} if {@code date} lies after today in every time zone. */
	static void requireNotInFuture(String field, LocalDate date, Clock clock) {
		if (date != null && date.isAfter(LocalDate.now(clock.withZone(EARLIEST_ZONE)))) {
			throw AtlasException.validation(field, "PastOrPresent", "must not be in the future");
		}
	}

	/** {@code 400} if both bounds are given and {@code from} is after {@code to}. */
	static void requireRange(LocalDate from, LocalDate to) {
		if (from != null && to != null && from.isAfter(to)) {
			throw AtlasException.validation("to", "InvalidRange", "must not be before from");
		}
	}

	static String text(String value) {
		return value == null || value.isBlank() ? null : value.strip();
	}

}
