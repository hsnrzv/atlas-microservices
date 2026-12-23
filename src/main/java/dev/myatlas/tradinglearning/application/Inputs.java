package dev.myatlas.tradinglearning.application;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Component;

import dev.myatlas.shared.OwnerId;
import dev.myatlas.shared.error.AtlasException;
import dev.myatlas.shared.error.FieldViolation;
import dev.myatlas.tradinglearning.domain.TradingTopicRepository;

/** Checks shared by the trading-learning services: texts, dates and topic references. */
@Component
class Inputs {

	/** The time zone that reaches a calendar day first, so that "today" is never in the future anywhere. */
	private static final ZoneOffset EARLIEST_ZONE = ZoneOffset.ofHours(14);

	private final TradingTopicRepository topics;

	private final Clock clock;

	Inputs(TradingTopicRepository topics, Clock clock) {
		this.topics = topics;
		this.clock = clock;
	}

	/** Adds an error if {@code date} is after today in every time zone. */
	void notInFuture(List<FieldViolation> errors, String field, LocalDate date) {
		if (date != null && date.isAfter(LocalDate.now(clock.withZone(EARLIEST_ZONE)))) {
			errors.add(FieldViolation.of(field, "PastOrPresent", "must not be in the future"));
		}
	}

	/** A {@code tradingTopicId} in a body must be one of the owner's topics ({@code 404}). */
	void requireTopic(OwnerId owner, UUID topicId) {
		if (topicId != null && !topics.existsByIdAndOwnerId(topicId, owner.value())) {
			throw AtlasException.notFound("Trading topic");
		}
	}

	/** {@code from}/{@code to} query filters: {@code to} must not be before {@code from} ({@code 400}). */
	static void requireRange(LocalDate from, LocalDate to) {
		if (from != null && to != null && to.isBefore(from)) {
			throw AtlasException.validation("to", "InvalidRange", "must not be before from");
		}
	}

	static String text(String value) {
		return value == null || value.isBlank() ? null : value.strip();
	}

}
