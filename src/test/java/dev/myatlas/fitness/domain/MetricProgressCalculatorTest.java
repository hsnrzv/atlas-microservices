package dev.myatlas.fitness.domain;

import static dev.myatlas.fitness.domain.FitnessMetricDirection.DECREASE;
import static dev.myatlas.fitness.domain.FitnessMetricDirection.INCREASE;
import static dev.myatlas.fitness.domain.FitnessMetricDirection.MAINTAIN;
import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.junit.jupiter.api.Test;

import dev.myatlas.fitness.domain.MetricProgressCalculator.MetricProgress;
import dev.myatlas.fitness.domain.MetricProgressCalculator.Reading;

class MetricProgressCalculatorTest {

	private static final Reading FIRST = new Reading(LocalDate.of(2026, 1, 1), new BigDecimal("82.4"));

	private static final Reading LATEST = new Reading(LocalDate.of(2026, 3, 1), new BigDecimal("78.9"));

	@Test
	void withoutEntriesOnlyTheCountIsKnown() {
		assertThat(MetricProgressCalculator.progress(DECREASE, new BigDecimal("75"), null, null, 0))
			.isEqualTo(new MetricProgress(null, null, null, null, null, 0));
	}

	@Test
	void changeAndRemainderKeepTheirSign() {
		MetricProgress progress = MetricProgressCalculator.progress(DECREASE, new BigDecimal("75"), FIRST, LATEST, 2);
		assertThat(progress.first()).isEqualTo(FIRST);
		assertThat(progress.latest()).isEqualTo(LATEST);
		assertThat(progress.change()).isEqualByComparingTo("-3.5");
		assertThat(progress.remainingToTarget()).isEqualByComparingTo("-3.9");
		assertThat(progress.targetReached()).isFalse();
		assertThat(progress.entryCount()).isEqualTo(2);
	}

	@Test
	void reachedDependsOnTheDirectionAndIncludesTheTarget() {
		assertThat(MetricProgressCalculator.progress(DECREASE, new BigDecimal("78.9"), FIRST, LATEST, 2)
			.targetReached()).isTrue();
		assertThat(MetricProgressCalculator.progress(DECREASE, new BigDecimal("78.8"), FIRST, LATEST, 2)
			.targetReached()).isFalse();
		assertThat(MetricProgressCalculator.progress(INCREASE, new BigDecimal("78.9"), FIRST, LATEST, 2)
			.targetReached()).isTrue();
		assertThat(MetricProgressCalculator.progress(INCREASE, new BigDecimal("79"), FIRST, LATEST, 2)
			.targetReached()).isFalse();
		assertThat(MetricProgressCalculator.progress(MAINTAIN, new BigDecimal("78.9"), FIRST, LATEST, 2)
			.targetReached()).isNull();
	}

	@Test
	void withoutTargetThereIsNoRemainderOrReachedState() {
		MetricProgress progress = MetricProgressCalculator.progress(INCREASE, null, LATEST, LATEST, 1);
		assertThat(progress.change()).isEqualByComparingTo("0");
		assertThat(progress.remainingToTarget()).isNull();
		assertThat(progress.targetReached()).isNull();
	}

}
