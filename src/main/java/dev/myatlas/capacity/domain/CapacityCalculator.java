package dev.myatlas.capacity.domain;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import dev.myatlas.capacity.CapacityConflictType;
import dev.myatlas.capacity.CapacitySummary;

/**
 * Computes the capacity of one week from the owner's data (BE-6.13); pure, no I/O. The week is the seven days from
 * {@code weekStart}:
 * <ul>
 * <li>available: the availability entry with the latest {@code effectiveFrom} on or before {@code weekStart};</li>
 * <li>committed: {@code WEEKLY} commitments whose period overlaps the week, {@code ONE_TIME} commitments dated in
 * it;</li>
 * <li>planned: time plan entries of the given (active) goals whose period overlaps the week;</li>
 * <li>free: available − committed.</li>
 * </ul>
 * Conflicts are reported, never resolved.
 */
public final class CapacityCalculator {

	private static final Comparator<TimeCommitment> COMMITMENT_ORDER = Comparator
		.comparing(TimeCommitment::getEffectiveFrom)
		.thenComparing(TimeCommitment::getTitle)
		.thenComparing(TimeCommitment::getId);

	private static final Comparator<TimePlan> PLAN_ORDER = Comparator
		.comparing((TimePlan entry) -> entry.getNodeId() != null)
		.thenComparing(TimePlan::getPeriodFrom)
		.thenComparing(TimePlan::getId);

	private CapacityCalculator() {
	}

	/**
	 * @param availability all of the owner's availability entries
	 * @param commitments the owner's commitments (others than the week's are ignored)
	 * @param goals the owner's active goals in display order
	 * @param plans time plan entries (entries of goals not in {@code goals} are ignored)
	 */
	public static CapacitySummary weekSummary(LocalDate weekStart, List<WeeklyAvailability> availability,
			List<TimeCommitment> commitments, List<Goal> goals, List<TimePlan> plans) {
		LocalDate weekEnd = weekStart.plusDays(6);
		WeeklyAvailability inEffect = availability.stream()
			.filter(entry -> !entry.getEffectiveFrom().isAfter(weekStart))
			.max(Comparator.comparing(WeeklyAvailability::getEffectiveFrom))
			.orElse(null);
		Integer available = inEffect == null ? null : inEffect.weeklyMinutes();

		List<CapacitySummary.CommitmentTime> weekCommitments = commitments.stream()
			.filter(commitment -> takesPlace(commitment, weekStart, weekEnd))
			.sorted(COMMITMENT_ORDER)
			.map(commitment -> new CapacitySummary.CommitmentTime(commitment.getId(), commitment.getTitle(),
					commitment.getMinutes()))
			.toList();
		int committed = weekCommitments.stream().mapToInt(CapacitySummary.CommitmentTime::minutes).sum();

		List<CapacitySummary.PlannedTime> planned = new ArrayList<>();
		List<CapacitySummary.UnplannedEstimate> unplanned = new ArrayList<>();
		for (Goal goal : goals) {
			List<TimePlan> entries = plans.stream()
				.filter(entry -> entry.getGoalId().equals(goal.id()) && overlaps(entry, weekStart, weekEnd))
				.sorted(PLAN_ORDER)
				.toList();
			for (TimePlan entry : entries) {
				planned.add(new CapacitySummary.PlannedTime(goal.id(), goal.title(), entry.getNodeId(),
						entry.getNodeId() == null ? null : goal.nodeTitles().get(entry.getNodeId()),
						entry.getMinutesPerWeek()));
			}
			Integer estimate = goal.expectedWeeklyEffortMinutes();
			if (entries.isEmpty() && estimate != null && estimate > 0) {
				unplanned.add(new CapacitySummary.UnplannedEstimate(goal.id(), goal.title(), estimate));
			}
		}
		int plannedMinutes = planned.stream().mapToInt(CapacitySummary.PlannedTime::minutesPerWeek).sum();
		Integer free = available == null ? null : available - committed;

		return new CapacitySummary(weekStart, weekEnd, available,
				inEffect == null ? null
						: new CapacitySummary.AvailabilityRef(inEffect.getEffectiveFrom(), inEffect.getMode()),
				committed, free, plannedMinutes, weekCommitments, List.copyOf(planned), List.copyOf(unplanned),
				conflicts(available, committed, plannedMinutes));
	}

	private static List<CapacitySummary.Conflict> conflicts(Integer available, int committed, int planned) {
		List<CapacitySummary.Conflict> conflicts = new ArrayList<>();
		if (available == null) {
			if (planned + committed > 0) {
				conflicts.add(new CapacitySummary.Conflict(CapacityConflictType.NO_AVAILABILITY, planned + committed,
						"No availability is set for this week, so the " + duration(planned + committed)
								+ " of planned and committed time cannot be checked. Add your available time."));
			}
			return List.copyOf(conflicts);
		}
		if (committed > available) {
			conflicts.add(new CapacitySummary.Conflict(CapacityConflictType.COMMITMENTS_EXCEED_AVAILABILITY,
					committed - available, "Your fixed commitments (" + duration(committed)
							+ ") exceed your available time (" + duration(available) + ") by "
							+ duration(committed - available) + "."));
		}
		int free = Math.max(available - committed, 0);
		if (planned > free) {
			conflicts.add(new CapacitySummary.Conflict(CapacityConflictType.OVER_CAPACITY, planned - free,
					"You planned " + duration(planned) + " for your goals but only have " + duration(free)
							+ " of free time; that is " + duration(planned - free)
							+ " too much. Reduce or move some plans."));
		}
		return List.copyOf(conflicts);
	}

	private static boolean takesPlace(TimeCommitment commitment, LocalDate weekStart, LocalDate weekEnd) {
		LocalDate from = commitment.getEffectiveFrom();
		if (commitment.getRecurrence() == CommitmentRecurrence.ONE_TIME) {
			return !from.isBefore(weekStart) && !from.isAfter(weekEnd);
		}
		return overlaps(from, commitment.getEffectiveTo(), weekStart, weekEnd);
	}

	private static boolean overlaps(TimePlan entry, LocalDate weekStart, LocalDate weekEnd) {
		return overlaps(entry.getPeriodFrom(), entry.getPeriodTo(), weekStart, weekEnd);
	}

	private static boolean overlaps(LocalDate from, LocalDate to, LocalDate weekStart, LocalDate weekEnd) {
		return !from.isAfter(weekEnd) && (to == null || !to.isBefore(weekStart));
	}

	/** {@code 330} → {@code "5 h 30 min"}, {@code 120} → {@code "2 h"}, {@code 45} → {@code "45 min"}. */
	static String duration(int minutes) {
		int hours = minutes / 60;
		int rest = minutes % 60;
		if (hours == 0) {
			return rest + " min";
		}
		return rest == 0 ? hours + " h" : hours + " h " + rest + " min";
	}

	/** An active goal as the calculator needs it; {@code nodeTitles} maps the goal's node ids to their titles. */
	public record Goal(UUID id, String title, Integer expectedWeeklyEffortMinutes, Map<UUID, String> nodeTitles) {
	}

}
