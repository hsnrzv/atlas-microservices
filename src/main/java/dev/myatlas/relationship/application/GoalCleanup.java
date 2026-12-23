package dev.myatlas.relationship.application;

import java.time.Clock;
import java.time.Instant;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import dev.myatlas.goals.GoalDeleted;
import dev.myatlas.goals.GoalNodesDeleted;
import dev.myatlas.relationship.domain.LivingPlanRepository;

/**
 * Clears living-plan references to deleted goals and nodes in the deleting transaction (BE-8.52); the plans and
 * their requirements stay.
 */
@Component("relationshipGoalCleanup")
@Transactional
class GoalCleanup {

	private final LivingPlanRepository plans;

	private final Clock clock;

	GoalCleanup(LivingPlanRepository plans, Clock clock) {
		this.plans = plans;
		this.clock = clock;
	}

	@EventListener
	void on(GoalDeleted event) {
		Instant now = clock.instant();
		plans.findByOwnerIdAndGoalId(event.owner().value(), event.goalId()).forEach(plan -> plan.detachGoal(now));
	}

	@EventListener
	void on(GoalNodesDeleted event) {
		Instant now = clock.instant();
		plans.findByOwnerIdAndNodeIdIn(event.owner().value(), event.nodeIds()).forEach(plan -> plan.detachNode(now));
	}

}
