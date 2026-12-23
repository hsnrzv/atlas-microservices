package dev.myatlas.fitness.application;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dev.myatlas.capacity.CapacityQueries;
import dev.myatlas.capacity.CapacitySummary;
import dev.myatlas.fitness.domain.FitnessProfile;
import dev.myatlas.fitness.domain.FitnessProfileRepository;
import dev.myatlas.shared.OwnerId;

/** {@code GET /fitness/week} (BE-8.26): a read model over sessions, the profile and capacity; nothing is stored. */
@Service
@Transactional(readOnly = true)
public class FitnessWeekService {

	private final FitnessProfileRepository profiles;

	private final CapacityQueries capacity;

	private final JdbcClient jdbc;

	private final Clock clock;

	FitnessWeekService(FitnessProfileRepository profiles, CapacityQueries capacity, JdbcClient jdbc, Clock clock) {
		this.profiles = profiles;
		this.capacity = capacity;
		this.jdbc = jdbc;
		this.clock = clock;
	}

	/** The ISO week (Monday to Sunday) containing {@code weekOf}; without it, the week of today in UTC. */
	public FitnessWeekView week(OwnerId owner, LocalDate weekOf) {
		LocalDate day = weekOf != null ? weekOf : LocalDate.now(clock);
		LocalDate weekStart = day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
		LocalDate weekEnd = weekStart.plusDays(6);
		FitnessProfile profile = profiles.findByOwnerId(owner.value()).orElse(null);
		Integer target = profile == null ? null : profile.values().targetSessionsPerWeek();
		UUID goalId = profile == null ? null : profile.getGoalLink().goalId();
		int[] sessions = jdbc.sql("""
				select count(*), coalesce(sum(duration_minutes), 0) from fitness_training_session
				 where owner_id = :owner and occurred_on between :from and :to""")
			.param("owner", owner.value())
			.param("from", weekStart)
			.param("to", weekEnd)
			.query((rs, row) -> new int[] { rs.getInt(1), rs.getInt(2) })
			.single();
		CapacitySummary summary = capacity.weekSummary(owner, weekStart);
		Integer planned = goalId == null ? null
				: summary.plans()
					.stream()
					.filter(plan -> goalId.equals(plan.goalId()))
					.mapToInt(CapacitySummary.PlannedTime::minutesPerWeek)
					.sum();
		return new FitnessWeekView(weekStart, weekEnd, target, sessions[0], sessions[1],
				target == null ? null : sessions[0] >= target, goalId, planned, summary.conflicts());
	}

}
