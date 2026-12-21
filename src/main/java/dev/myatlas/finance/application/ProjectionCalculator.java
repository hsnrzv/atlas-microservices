package dev.myatlas.finance.application;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import dev.myatlas.shared.money.Frequency;

/**
 * The deterministic part of a projection (§7.3, calculation version {@value #VERSION}): in which months an amount
 * falls. Occurrences start on {@code from} and repeat by calendar steps ({@code from + k} weeks, months, quarters or
 * years; month ends are clamped), up to and including {@code to}. {@code ONE_TIME} falls on {@code from};
 * {@code CUSTOM} uses the schedule's due dates. Nothing is spread or rounded.
 */
public final class ProjectionCalculator {

	/** Bumped whenever the occurrence rules or the formula change (stored with snapshots, §12.4). */
	public static final String VERSION = "1";

	/** A due amount on a date (a {@code CUSTOM} schedule item). */
	public record Due(LocalDate date, BigDecimal amount) {
	}

	private ProjectionCalculator() {
	}

	/**
	 * The amount per month within {@code start .. start + months - 1}; months without an occurrence are absent.
	 * {@code schedule} is only used for {@code CUSTOM}.
	 */
	public static Map<YearMonth, BigDecimal> amounts(BigDecimal amount, Frequency frequency, LocalDate from,
			LocalDate to, List<Due> schedule, YearMonth start, int months) {
		LocalDate first = start.atDay(1);
		LocalDate last = start.plusMonths(months - 1L).atEndOfMonth();
		Map<YearMonth, BigDecimal> result = new TreeMap<>();
		if (frequency == Frequency.CUSTOM) {
			for (Due due : schedule) {
				if (!due.date().isBefore(first) && !due.date().isAfter(last)) {
					result.merge(YearMonth.from(due.date()), due.amount(), BigDecimal::add);
				}
			}
			return result;
		}
		LocalDate end = to == null || to.isAfter(last) ? last : to;
		for (long k = 0;; k++) {
			LocalDate date = occurrence(from, frequency, k);
			if (date.isAfter(end)) {
				break;
			}
			if (!date.isBefore(first)) {
				result.merge(YearMonth.from(date), amount, BigDecimal::add);
			}
			if (frequency == Frequency.ONE_TIME) {
				break;
			}
		}
		return result;
	}

	private static LocalDate occurrence(LocalDate from, Frequency frequency, long k) {
		return switch (frequency) {
			case ONE_TIME -> from;
			case WEEKLY -> from.plusWeeks(k);
			case MONTHLY -> from.plusMonths(k);
			case QUARTERLY -> from.plusMonths(3 * k);
			case YEARLY -> from.plusYears(k);
			case CUSTOM -> throw new IllegalArgumentException("CUSTOM has no recurrence");
		};
	}

}
