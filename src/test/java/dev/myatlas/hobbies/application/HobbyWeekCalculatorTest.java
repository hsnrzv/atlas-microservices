package dev.myatlas.hobbies.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import dev.myatlas.capacity.CapacityConflictType;
import dev.myatlas.capacity.CapacitySummary;
import dev.myatlas.capacity.CapacitySummary.Conflict;
import dev.myatlas.capacity.CapacitySummary.PlannedTime;
import dev.myatlas.hobbies.domain.GoalLink;
import dev.myatlas.hobbies.domain.Hobby;
import dev.myatlas.hobbies.domain.HobbyPracticeSession;
import dev.myatlas.hobbies.domain.HobbyStatus;

class HobbyWeekCalculatorTest {

	private static final Instant NOW = Instant.parse("2026-03-04T10:00:00Z");

	private static final LocalDate MONDAY = LocalDate.of(2026, 3, 2);

	private static final UUID OWNER = UUID.randomUUID();

	@Test
	void countsTheWeeksSessionsPerHobbyAndSumsThePlansOfItsGoal() {
		UUID goal = UUID.randomUUID();
		UUID otherGoal = UUID.randomUUID();
		Hobby guitar = hobby("Guitar", 3, new GoalLink(goal, null));
		Hobby chess = hobby("Chess", null, GoalLink.NONE);
		Hobby photo = hobby("Photography", 2, new GoalLink(otherGoal, null));
		List<HobbyPracticeSession> sessions = List.of(session(guitar, MONDAY, 30),
				session(guitar, MONDAY.plusDays(6), 45), session(guitar, MONDAY.minusDays(1), 60),
				session(guitar, MONDAY.plusDays(7), 60), session(chess, MONDAY.plusDays(2), 20));
		CapacitySummary capacity = summary(
				List.of(plan(goal, null, 120), plan(goal, UUID.randomUUID(), 60), plan(UUID.randomUUID(), null, 90)),
				List.of());

		HobbyWeek week = HobbyWeekCalculator.week(MONDAY, List.of(guitar, chess, photo), sessions, capacity);

		assertThat(week.weekStart()).isEqualTo(MONDAY);
		assertThat(week.weekEnd()).isEqualTo(LocalDate.of(2026, 3, 8));
		assertThat(week.entries()).containsExactly(
				new HobbyWeek.Entry(guitar.getId(), "Guitar", 3, 2, 75, 180),
				new HobbyWeek.Entry(chess.getId(), "Chess", null, 1, 20, null),
				new HobbyWeek.Entry(photo.getId(), "Photography", 2, 0, 0, 0));
		assertThat(week.capacityConflicts()).isEmpty();
	}

	@Test
	void reportsTheWeeksConflictTypesOnceEachAndIgnoresSessionsOfUnlistedHobbies() {
		Hobby listed = hobby("Guitar", null, GoalLink.NONE);
		Hobby unlisted = hobby("Chess", null, GoalLink.NONE);
		CapacitySummary capacity = summary(List.of(),
				List.of(conflict(CapacityConflictType.OVER_CAPACITY), conflict(CapacityConflictType.NO_AVAILABILITY),
						conflict(CapacityConflictType.OVER_CAPACITY)));

		HobbyWeek week = HobbyWeekCalculator.week(MONDAY, List.of(listed), List.of(session(unlisted, MONDAY, 30)),
				capacity);

		assertThat(week.entries()).containsExactly(new HobbyWeek.Entry(listed.getId(), "Guitar", null, 0, 0, null));
		assertThat(week.capacityConflicts()).containsExactly(CapacityConflictType.OVER_CAPACITY,
				CapacityConflictType.NO_AVAILABILITY);
	}

	private static Hobby hobby(String name, Integer targetSessions, GoalLink link) {
		return new Hobby(OWNER, new Hobby.Values(name, 3, HobbyStatus.ACTIVE, null, null, targetSessions, null, link,
				null), NOW);
	}

	private static HobbyPracticeSession session(Hobby hobby, LocalDate on, int minutes) {
		return new HobbyPracticeSession(OWNER, hobby.getId(), new HobbyPracticeSession.Values(on, minutes, null), NOW);
	}

	private static PlannedTime plan(UUID goal, UUID node, int minutes) {
		return new PlannedTime(goal, "Goal", node, node == null ? null : "Node", minutes);
	}

	private static Conflict conflict(CapacityConflictType type) {
		return new Conflict(type, 60, type.name());
	}

	private static CapacitySummary summary(List<PlannedTime> plans, List<Conflict> conflicts) {
		return new CapacitySummary(MONDAY, MONDAY.plusDays(6), null, null, 0, null,
				plans.stream().mapToInt(PlannedTime::minutesPerWeek).sum(), List.of(), plans, List.of(), conflicts);
	}

}
