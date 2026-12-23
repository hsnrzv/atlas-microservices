package dev.myatlas.hobbies.application;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import dev.myatlas.capacity.CapacitySummary;
import dev.myatlas.hobbies.domain.Hobby;
import dev.myatlas.hobbies.domain.HobbyPracticeSession;

/** Builds the hobby week (BE-8.15) from the active hobbies, the week's sessions and the week's capacity summary. */
final class HobbyWeekCalculator {

	private HobbyWeekCalculator() {
	}

	/**
	 * @param weekStart the Monday of the week
	 * @param activeHobbies the owner's active hobbies, in display order
	 * @param sessions practice sessions; only those of the listed hobbies within the week count
	 * @param capacity the capacity summary of the same week
	 */
	static HobbyWeek week(LocalDate weekStart, List<Hobby> activeHobbies, List<HobbyPracticeSession> sessions,
			CapacitySummary capacity) {
		LocalDate weekEnd = weekStart.plusDays(6);
		Map<UUID, List<HobbyPracticeSession>> byHobby = sessions.stream()
			.filter(session -> !session.getOccurredOn().isBefore(weekStart)
					&& !session.getOccurredOn().isAfter(weekEnd))
			.collect(Collectors.groupingBy(HobbyPracticeSession::getHobbyId));
		Map<UUID, Integer> plannedByGoal = capacity.plans()
			.stream()
			.collect(Collectors.groupingBy(CapacitySummary.PlannedTime::goalId,
					Collectors.summingInt(CapacitySummary.PlannedTime::minutesPerWeek)));
		List<HobbyWeek.Entry> entries = activeHobbies.stream().map(hobby -> {
			List<HobbyPracticeSession> own = byHobby.getOrDefault(hobby.getId(), List.of());
			UUID goalId = hobby.getGoalLink().goalId();
			return new HobbyWeek.Entry(hobby.getId(), hobby.getName(), hobby.getTargetSessionsPerWeek(), own.size(),
					own.stream().mapToInt(HobbyPracticeSession::getDurationMinutes).sum(),
					goalId == null ? null : plannedByGoal.getOrDefault(goalId, 0));
		}).toList();
		return new HobbyWeek(weekStart, weekEnd, entries,
				capacity.conflicts().stream().map(CapacitySummary.Conflict::type).distinct().toList());
	}

}
