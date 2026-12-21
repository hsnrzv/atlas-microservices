package dev.myatlas.finance.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import dev.myatlas.finance.application.ProjectionCalculator.Due;
import dev.myatlas.shared.money.Frequency;

class ProjectionCalculatorTest {

	private static final BigDecimal TEN = BigDecimal.TEN;

	private static final YearMonth JAN_2027 = YearMonth.of(2027, 1);

	private static Map<YearMonth, BigDecimal> amounts(Frequency frequency, String from, String to, int months) {
		return ProjectionCalculator.amounts(TEN, frequency, LocalDate.parse(from),
				to == null ? null : LocalDate.parse(to), List.of(), JAN_2027, months);
	}

	private static YearMonth month(int year, int month) {
		return YearMonth.of(year, month);
	}

	@Test
	void monthlyAmountsClampMonthEnds() {
		assertThat(amounts(Frequency.MONTHLY, "2026-10-31", null, 4)).containsExactly(
				Map.entry(month(2027, 1), TEN), Map.entry(month(2027, 2), TEN), Map.entry(month(2027, 3), TEN),
				Map.entry(month(2027, 4), TEN));
	}

	@Test
	void weeklyAmountsCountEachOccurrence() {
		assertThat(amounts(Frequency.WEEKLY, "2027-01-01", null, 2)).containsExactly(
				Map.entry(month(2027, 1), new BigDecimal("50")), Map.entry(month(2027, 2), new BigDecimal("40")));
	}

	@Test
	void quarterlyAndYearlyFollowTheStartDate() {
		assertThat(amounts(Frequency.QUARTERLY, "2026-11-15", null, 6)).containsOnlyKeys(month(2027, 2),
				month(2027, 5));
		assertThat(amounts(Frequency.YEARLY, "2024-02-29", null, 12)).containsOnlyKeys(month(2027, 2));
	}

	@Test
	void oneTimeAmountsFallOnTheirDateOnly() {
		assertThat(amounts(Frequency.ONE_TIME, "2026-12-31", null, 12)).isEmpty();
		assertThat(amounts(Frequency.ONE_TIME, "2027-03-05", null, 12)).containsOnlyKeys(month(2027, 3));
	}

	@Test
	void theEndDateIsInclusive() {
		assertThat(amounts(Frequency.MONTHLY, "2027-01-15", "2027-03-10", 12)).containsOnlyKeys(month(2027, 1),
				month(2027, 2));
		assertThat(amounts(Frequency.MONTHLY, "2027-01-15", "2027-03-15", 12)).hasSize(3);
	}

	@Test
	void customSchedulesUseTheirDueDatesWithinThePeriod() {
		List<Due> schedule = List.of(new Due(LocalDate.parse("2026-12-31"), TEN),
				new Due(LocalDate.parse("2027-02-01"), new BigDecimal("1.5")),
				new Due(LocalDate.parse("2027-02-28"), new BigDecimal("2.5")),
				new Due(LocalDate.parse("2027-04-01"), TEN));
		assertThat(ProjectionCalculator.amounts(TEN, Frequency.CUSTOM, LocalDate.parse("2026-12-01"), null, schedule,
				JAN_2027, 3))
			.containsExactly(Map.entry(month(2027, 2), new BigDecimal("4.0")));
	}

}
