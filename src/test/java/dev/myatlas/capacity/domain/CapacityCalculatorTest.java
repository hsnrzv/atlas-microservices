package dev.myatlas.capacity.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import dev.myatlas.capacity.AvailabilityMode;
import dev.myatlas.capacity.CapacityConflictType;
import dev.myatlas.capacity.CapacitySummary;
import dev.myatlas.capacity.CapacitySummary.CommitmentTime;
import dev.myatlas.capacity.CapacitySummary.Conflict;

class CapacityCalculatorTest {

	private static final UUID OWNER = UUID.randomUUID();

	private static final LocalDate WEEK = LocalDate.of(2026, 11, 9);

	@Test
	void anEmptyWeekHasNoAvailabilityAndNoConflicts() {
		CapacitySummary summary = summary(List.of(), List.of(), List.of(), List.of());
		assertThat(summary.weekStart()).isEqualTo(WEEK);
		assertThat(summary.weekEnd()).isEqualTo(LocalDate.of(2026, 11, 15));
		assertThat(summary.availableMinutes()).isNull();
		assertThat(summary.availability()).isNull();
		assertThat(summary.freeMinutes()).isNull();
		assertThat(summary.committedMinutes()).isZero();
		assertThat(summary.plannedMinutes()).isZero();
		assertThat(summary.commitments()).isEmpty();
		assertThat(summary.plans()).isEmpty();
		assertThat(summary.unplannedEstimates()).isEmpty();
		assertThat(summary.conflicts()).isEmpty();
	}

	@Test
	void theEntryInEffectOnWeekStartGivesTheAvailableTime() {
		List<WeeklyAvailability> entries = List.of(total("2026-11-02", 600), weekdays("2026-11-16", 60, 120),
				total("2026-11-18", 900));
		assertThat(CapacityCalculator.weekSummary(LocalDate.of(2026, 11, 1), entries, List.of(), List.of(), List.of())
			.availableMinutes()).isNull();
		CapacitySummary first = CapacityCalculator.weekSummary(WEEK, entries, List.of(), List.of(), List.of());
		assertThat(first.availableMinutes()).isEqualTo(600);
		assertThat(first.availability())
			.isEqualTo(new CapacitySummary.AvailabilityRef(LocalDate.of(2026, 11, 2), AvailabilityMode.WEEKLY_TOTAL));
		assertThat(first.freeMinutes()).isEqualTo(600);
		CapacitySummary perWeekday = CapacityCalculator.weekSummary(LocalDate.of(2026, 11, 16), entries, List.of(),
				List.of(), List.of());
		assertThat(perWeekday.availableMinutes()).isEqualTo(5 * 60 + 2 * 120);
		assertThat(perWeekday.availability().mode()).isEqualTo(AvailabilityMode.PER_WEEKDAY);
	}

	@Test
	void commitmentsCountWhenTheyTakePlaceInTheWeek() {
		List<TimeCommitment> commitments = List.of(weekly("Work", 2400, "2026-01-05", null),
				weekly("Ended", 100, "2026-01-05", "2026-11-08"),
				weekly("Ends on week start", 10, "2026-10-01", "2026-11-09"),
				weekly("Starts on week end", 20, "2026-11-15", null), weekly("Later", 100, "2026-11-16", null),
				oneTime("Dentist", 90, "2026-11-12"), oneTime("Last day", 30, "2026-11-15"),
				oneTime("Before", 100, "2026-11-08"), oneTime("After", 100, "2026-11-16"));
		CapacitySummary summary = summary(List.of(total("2026-01-05", 3000)), commitments, List.of(), List.of());
		assertThat(summary.commitments()).extracting(CommitmentTime::title, CommitmentTime::minutes)
			.containsExactly(tuple("Work", 2400), tuple("Ends on week start", 10), tuple("Dentist", 90),
					tuple("Last day", 30), tuple("Starts on week end", 20));
		assertThat(summary.committedMinutes()).isEqualTo(2550);
		assertThat(summary.freeMinutes()).isEqualTo(450);
		assertThat(summary.conflicts()).isEmpty();
	}

	@Test
	void plansOfActiveGoalsInEffectCountAndEstimatesWithoutPlanAreListed() {
		UUID thesis = UUID.randomUUID();
		UUID chapter = UUID.randomUUID();
		UUID marathon = UUID.randomUUID();
		UUID piano = UUID.randomUUID();
		UUID paused = UUID.randomUUID();
		List<CapacityCalculator.Goal> goals = List.of(
				new CapacityCalculator.Goal(thesis, "Thesis", 300, Map.of(chapter, "Chapter 1")),
				new CapacityCalculator.Goal(marathon, "Marathon", 240, Map.of()),
				new CapacityCalculator.Goal(piano, "Piano", 0, Map.of()));
		List<TimePlan> plans = List.of(new TimePlan(thesis, chapter, 180, LocalDate.of(2026, 11, 1), null, null),
				new TimePlan(thesis, null, 60, LocalDate.of(2026, 11, 15), null, "Weekend"),
				new TimePlan(thesis, null, 500, LocalDate.of(2026, 10, 1), LocalDate.of(2026, 11, 8), null),
				new TimePlan(marathon, null, 120, LocalDate.of(2026, 11, 16), null, null),
				new TimePlan(paused, null, 999, LocalDate.of(2026, 1, 1), null, null));

		CapacitySummary summary = summary(List.of(total("2026-01-05", 600)), List.of(), goals, plans);

		assertThat(summary.plans()).containsExactly(
				new CapacitySummary.PlannedTime(thesis, "Thesis", null, null, 60),
				new CapacitySummary.PlannedTime(thesis, "Thesis", chapter, "Chapter 1", 180));
		assertThat(summary.plannedMinutes()).isEqualTo(240);
		assertThat(summary.unplannedEstimates())
			.containsExactly(new CapacitySummary.UnplannedEstimate(marathon, "Marathon", 240));
		assertThat(summary.conflicts()).isEmpty();
	}

	@Test
	void plannedOrCommittedTimeWithoutAvailabilityIsAConflict() {
		UUID goal = UUID.randomUUID();
		CapacitySummary summary = summary(List.of(), List.of(weekly("Work", 60, "2026-01-05", null)),
				List.of(new CapacityCalculator.Goal(goal, "Thesis", null, Map.of())),
				List.of(new TimePlan(goal, null, 270, LocalDate.of(2026, 1, 5), null, null)));
		assertThat(summary.conflicts()).singleElement().satisfies(conflict -> {
			assertThat(conflict.type()).isEqualTo(CapacityConflictType.NO_AVAILABILITY);
			assertThat(conflict.minutes()).isEqualTo(330);
			assertThat(conflict.message()).contains("5 h 30 min").contains("No availability");
		});
	}

	@Test
	void commitmentsBeyondTheAvailableTimeLeaveNoFreeTimeForPlans() {
		UUID goal = UUID.randomUUID();
		CapacitySummary summary = summary(List.of(total("2026-01-05", 600)),
				List.of(weekly("Work", 720, "2026-01-05", null)),
				List.of(new CapacityCalculator.Goal(goal, "Thesis", null, Map.of())),
				List.of(new TimePlan(goal, null, 45, LocalDate.of(2026, 1, 5), null, null)));
		assertThat(summary.freeMinutes()).isEqualTo(-120);
		assertThat(summary.conflicts()).extracting(Conflict::type, Conflict::minutes)
			.containsExactly(tuple(CapacityConflictType.COMMITMENTS_EXCEED_AVAILABILITY, 120),
					tuple(CapacityConflictType.OVER_CAPACITY, 45));
		assertThat(summary.conflicts().get(0).message()).contains("12 h").contains("10 h").contains("by 2 h");
		assertThat(summary.conflicts().get(1).message()).contains("45 min").contains("0 min");
	}

	@Test
	void plansBeyondTheFreeTimeAreOverCapacityAndAnExactFitIsNot() {
		UUID goal = UUID.randomUUID();
		List<CapacityCalculator.Goal> goals = List.of(new CapacityCalculator.Goal(goal, "Thesis", null, Map.of()));
		List<TimeCommitment> work = List.of(weekly("Work", 400, "2026-01-05", null));
		CapacitySummary fits = summary(List.of(total("2026-01-05", 600)), work, goals,
				List.of(new TimePlan(goal, null, 200, LocalDate.of(2026, 1, 5), null, null)));
		assertThat(fits.conflicts()).isEmpty();

		CapacitySummary over = summary(List.of(total("2026-01-05", 600)), work, goals,
				List.of(new TimePlan(goal, null, 290, LocalDate.of(2026, 1, 5), null, null)));
		assertThat(over.conflicts()).singleElement().satisfies(conflict -> {
			assertThat(conflict.type()).isEqualTo(CapacityConflictType.OVER_CAPACITY);
			assertThat(conflict.minutes()).isEqualTo(90);
			assertThat(conflict.message()).contains("4 h 50 min").contains("3 h 20 min").contains("1 h 30 min");
		});
	}

	@Test
	void durationsReadNaturally() {
		assertThat(CapacityCalculator.duration(0)).isEqualTo("0 min");
		assertThat(CapacityCalculator.duration(45)).isEqualTo("45 min");
		assertThat(CapacityCalculator.duration(120)).isEqualTo("2 h");
		assertThat(CapacityCalculator.duration(330)).isEqualTo("5 h 30 min");
	}

	private static CapacitySummary summary(List<WeeklyAvailability> availability, List<TimeCommitment> commitments,
			List<CapacityCalculator.Goal> goals, List<TimePlan> plans) {
		return CapacityCalculator.weekSummary(WEEK, availability, commitments, goals, plans);
	}

	private static WeeklyAvailability total(String from, int minutes) {
		return new WeeklyAvailability(OWNER, LocalDate.parse(from), AvailabilityMode.WEEKLY_TOTAL, minutes, null);
	}

	private static WeeklyAvailability weekdays(String from, int workday, int weekend) {
		Map<DayOfWeek, Integer> minutes = new EnumMap<>(DayOfWeek.class);
		for (DayOfWeek day : DayOfWeek.values()) {
			minutes.put(day, day.compareTo(DayOfWeek.SATURDAY) >= 0 ? weekend : workday);
		}
		return new WeeklyAvailability(OWNER, LocalDate.parse(from), AvailabilityMode.PER_WEEKDAY, null, minutes);
	}

	private static TimeCommitment weekly(String title, int minutes, String from, String to) {
		return new TimeCommitment(OWNER, new TimeCommitment.Values(title, CommitmentRecurrence.WEEKLY, null, minutes,
				LocalDate.parse(from), to == null ? null : LocalDate.parse(to), null), Instant.EPOCH);
	}

	private static TimeCommitment oneTime(String title, int minutes, String date) {
		return new TimeCommitment(OWNER, new TimeCommitment.Values(title, CommitmentRecurrence.ONE_TIME, null, minutes,
				LocalDate.parse(date), null, null), Instant.EPOCH);
	}

}
