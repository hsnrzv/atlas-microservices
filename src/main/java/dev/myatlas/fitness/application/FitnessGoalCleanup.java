package dev.myatlas.fitness.application;

import java.time.Clock;
import java.time.Instant;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import dev.myatlas.fitness.domain.FitnessMetricRepository;
import dev.myatlas.fitness.domain.FitnessProfileRepository;
import dev.myatlas.goals.GoalDeleted;
import dev.myatlas.goals.GoalNodesDeleted;

/**
 * Clears the goal and node links of the profile and metrics in the transaction that deletes the goal or nodes
 * (README §2.3); the fitness data itself stays.
 */
@Component
@Transactional
class FitnessGoalCleanup {

	private final FitnessProfileRepository profiles;

	private final FitnessMetricRepository metrics;

	private final Clock clock;

	FitnessGoalCleanup(FitnessProfileRepository profiles, FitnessMetricRepository metrics, Clock clock) {
		this.profiles = profiles;
		this.metrics = metrics;
		this.clock = clock;
	}

	@EventListener
	void on(GoalDeleted event) {
		Instant now = clock.instant();
		profiles.findByOwnerIdAndGoalId(event.owner().value(), event.goalId())
			.forEach(profile -> profile.detachGoal(now));
		metrics.findByOwnerIdAndGoalId(event.owner().value(), event.goalId())
			.forEach(metric -> metric.detachGoal(now));
	}

	@EventListener
	void on(GoalNodesDeleted event) {
		Instant now = clock.instant();
		profiles.findByOwnerIdAndNodeIdIn(event.owner().value(), event.nodeIds())
			.forEach(profile -> profile.detachNode(now));
		metrics.findByOwnerIdAndNodeIdIn(event.owner().value(), event.nodeIds())
			.forEach(metric -> metric.detachNode(now));
	}

}
