package dev.myatlas.shared.time;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.api.Test;

class PlannedDateTest {

	@ParameterizedTest
	@CsvSource({ "DAY,2027-05-17,2027-05-17,2027-05-17", "APPROXIMATE,2027-05-17,2027-05-17,2027-05-17",
			"MONTH,2027-02-17,2027-02-01,2027-02-28", "QUARTER,2027-05-17,2027-04-01,2027-06-30",
			"QUARTER,2027-12-31,2027-10-01,2027-12-31", "YEAR,2028-05-17,2028-01-01,2028-12-31" })
	void normalisesToThePeriodStart(DatePrecision precision, LocalDate given, LocalDate earliest, LocalDate latest) {
		PlannedDate date = PlannedDate.of(given, precision);
		assertThat(date.date()).isEqualTo(earliest);
		assertThat(date.earliestDay()).isEqualTo(earliest);
		assertThat(date.latestDay()).isEqualTo(latest);
	}

	@Test
	void nullableFactory() {
		assertThat(PlannedDate.ofNullable(null, DatePrecision.DAY)).isNull();
		assertThat(PlannedDate.ofNullable(LocalDate.of(2027, 1, 2), null)).isNull();
		assertThat(PlannedDate.day(LocalDate.of(2027, 1, 2)).precision()).isEqualTo(DatePrecision.DAY);
		assertThat(new PlannedDate(null, DatePrecision.MONTH).date()).isNull();
	}

}
