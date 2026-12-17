package dev.myatlas.capacity.application;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dev.myatlas.capacity.CapacityQueries;
import dev.myatlas.capacity.CapacitySummary;
import dev.myatlas.capacity.domain.CapacityCalculator;
import dev.myatlas.capacity.domain.TimeCommitmentRepository;
import dev.myatlas.capacity.domain.TimePlanRepository;
import dev.myatlas.capacity.domain.WeeklyAvailabilityRepository;
import dev.myatlas.goals.GoalQueries;
import dev.myatlas.goals.GoalQueries.GoalSnapshot;
import dev.myatlas.goals.GoalQueries.NodeSnapshot;
import dev.myatlas.goals.GoalStatus;
import dev.myatlas.shared.OwnerId;

/** The weekly capacity summary (BE-6.13); the numbers come from {@link CapacityCalculator}. */
@Service
@Transactional(readOnly = true)
public class CapacitySummaryService implements CapacityQueries {

	private final WeeklyAvailabilityRepository availability;

	private final TimeCommitmentRepository commitments;

	private final TimePlanRepository plans;

	private final GoalQueries goals;

	private final Clock clock;

	CapacitySummaryService(WeeklyAvailabilityRepository availability, TimeCommitmentRepository commitments,
			TimePlanRepository plans, GoalQueries goals, Clock clock) {
		this.availability = availability;
		this.commitments = commitments;
		this.plans = plans;
		this.goals = goals;
		this.clock = clock;
	}

	/** {@code GET /capacity/summary}: without {@code weekOf}, the ISO week (from Monday) of today in UTC. */
	public CapacitySummary summary(OwnerId owner, LocalDate weekOf) {
		LocalDate weekStart = weekOf != null ? weekOf
				: LocalDate.now(clock).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
		return weekSummary(owner, weekStart);
	}

	@Override
	public CapacitySummary weekSummary(OwnerId owner, LocalDate weekStart) {
		List<CapacityCalculator.Goal> active = goals.snapshots(owner, Set.of(GoalStatus.ACTIVE))
			.stream()
			.map(CapacitySummaryService::goal)
			.toList();
		List<UUID> goalIds = active.stream().map(CapacityCalculator.Goal::id).toList();
		return CapacityCalculator.weekSummary(weekStart,
				availability.findByOwnerIdOrderByEffectiveFromAsc(owner.value()),
				commitments.findInPeriod(owner.value(), weekStart, weekStart.plusDays(6)), active,
				goalIds.isEmpty() ? List.of() : plans.findByGoalIdIn(goalIds));
	}

	private static CapacityCalculator.Goal goal(GoalSnapshot goal) {
		Map<UUID, String> nodeTitles = goal.nodes()
			.stream()
			.collect(Collectors.toMap(NodeSnapshot::id, NodeSnapshot::title));
		return new CapacityCalculator.Goal(goal.id(), goal.title(), goal.expectedWeeklyEffortMinutes(), nodeTitles);
	}

}
