package dev.myatlas.freelance.application;

import java.time.Clock;
import java.time.Instant;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import dev.myatlas.freelance.domain.FreelanceProfileRepository;
import dev.myatlas.freelance.domain.FreelanceProjectRepository;
import dev.myatlas.goals.GoalDeleted;
import dev.myatlas.goals.GoalNodesDeleted;

/**
 * Clears freelance references to deleted goals and nodes in the deleting transaction (BE-8.35); the profile and the
 * projects themselves stay.
 */
@Component("freelanceGoalCleanup")
@Transactional
class GoalCleanup {

	private final FreelanceProfileRepository profiles;

	private final FreelanceProjectRepository projects;

	private final Clock clock;

	GoalCleanup(FreelanceProfileRepository profiles, FreelanceProjectRepository projects, Clock clock) {
		this.profiles = profiles;
		this.projects = projects;
		this.clock = clock;
	}

	@EventListener
	void on(GoalDeleted event) {
		Instant now = clock.instant();
		profiles.findByOwnerIdAndGoalId(event.owner().value(), event.goalId())
			.ifPresent(profile -> profile.detachGoal(now));
		projects.findByOwnerIdAndGoalId(event.owner().value(), event.goalId())
			.forEach(project -> project.detachGoal(now));
	}

	@EventListener
	void on(GoalNodesDeleted event) {
		Instant now = clock.instant();
		profiles.findByOwnerIdAndNodeIdIn(event.owner().value(), event.nodeIds())
			.ifPresent(profile -> profile.detachNode(now));
		projects.findByOwnerIdAndNodeIdIn(event.owner().value(), event.nodeIds())
			.forEach(project -> project.detachNode(now));
	}

}
