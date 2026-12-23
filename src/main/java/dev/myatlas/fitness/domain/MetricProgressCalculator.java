package dev.myatlas.fitness.domain;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Derives a metric's progress from its first and latest entry: plain arithmetic on the owner's own numbers, with no
 * health inference (project-instruction §6.5).
 */
public final class MetricProgressCalculator {

	private MetricProgressCalculator() {
	}

	/**
	 * @param first the earliest entry (by date, then creation), or {@code null} without entries
	 * @param latest the most recent entry, or {@code null} without entries
	 */
	public static MetricProgress progress(FitnessMetricDirection direction, BigDecimal target, Reading first,
			Reading latest, long entryCount) {
		if (latest == null || first == null) {
			return new MetricProgress(null, null, null, null, null, entryCount);
		}
		BigDecimal change = latest.value().subtract(first.value());
		BigDecimal remaining = target == null ? null : target.subtract(latest.value());
		Boolean reached = target == null ? null : switch (direction) {
			case INCREASE -> latest.value().compareTo(target) >= 0;
			case DECREASE -> latest.value().compareTo(target) <= 0;
			case MAINTAIN -> null;
		};
		return new MetricProgress(first, latest, change, remaining, reached, entryCount);
	}

	/** A dated value in the metric's unit. */
	public record Reading(LocalDate measuredOn, BigDecimal value) {
	}

	/**
	 * The derived progress; {@code change} is {@code latest - first}, {@code remainingToTarget} is
	 * {@code target - latest} (sign as is). Everything but {@code entryCount} is {@code null} without entries;
	 * {@code remainingToTarget} and {@code targetReached} are {@code null} without a target, and
	 * {@code targetReached} is {@code null} for {@code MAINTAIN}.
	 */
	public record MetricProgress(Reading first, Reading latest, BigDecimal change, BigDecimal remainingToTarget,
			Boolean targetReached, long entryCount) {
	}

}
