package dev.myatlas.hobbies.application;

import java.time.Clock;
import java.time.Instant;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import dev.myatlas.goals.GoalDeleted;
import dev.myatlas.goals.GoalNodesDeleted;
import dev.myatlas.hobbies.domain.HobbyRepository;

/**
 * Clears hobby references to deleted goals and nodes in the deleting transaction (BE-8.14); the hobbies, their
 * assessments and sessions stay and the hobby's version increases.
 */
@Component("hobbyGoalCleanup")
@Transactional
class GoalCleanup {

	private final HobbyRepository hobbies;

	private final Clock clock;

	GoalCleanup(HobbyRepository hobbies, Clock clock) {
		this.hobbies = hobbies;
		this.clock = clock;
	}

	@EventListener
	void on(GoalDeleted event) {
		Instant now = clock.instant();
		hobbies.findByOwnerIdAndGoalId(event.owner().value(), event.goalId()).forEach(hobby -> hobby.detachGoal(now));
	}

	@EventListener
	void on(GoalNodesDeleted event) {
		Instant now = clock.instant();
		hobbies.findByOwnerIdAndNodeIdIn(event.owner().value(), event.nodeIds())
			.forEach(hobby -> hobby.detachNode(now));
	}

}
