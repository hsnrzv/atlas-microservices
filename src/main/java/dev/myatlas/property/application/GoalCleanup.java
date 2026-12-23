package dev.myatlas.property.application;

import java.time.Clock;
import java.time.Instant;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import dev.myatlas.goals.GoalDeleted;
import dev.myatlas.goals.GoalNodesDeleted;
import dev.myatlas.property.domain.PropertyCandidateRepository;

/**
 * Clears candidate references to deleted goals and nodes in the deleting transaction (BE-8.44); the candidates
 * themselves stay and their version increases.
 */
@Component("propertyGoalCleanup")
@Transactional
class GoalCleanup {

	private final PropertyCandidateRepository candidates;

	private final Clock clock;

	GoalCleanup(PropertyCandidateRepository candidates, Clock clock) {
		this.candidates = candidates;
		this.clock = clock;
	}

	@EventListener
	void on(GoalDeleted event) {
		Instant now = clock.instant();
		candidates.findByOwnerIdAndGoalId(event.owner().value(), event.goalId())
			.forEach(candidate -> candidate.detachGoal(now));
	}

	@EventListener
	void on(GoalNodesDeleted event) {
		Instant now = clock.instant();
		candidates.findByOwnerIdAndNodeIdIn(event.owner().value(), event.nodeIds())
			.forEach(candidate -> candidate.detachNode(now));
	}

}
